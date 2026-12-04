package com.pm.patientservice.service;

import com.pm.patientservice.dto.PagedPatientResponseDTO;
import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.exception.EmailAlreadyExistsException;
import com.pm.patientservice.exception.PatientNotFoundException;
import com.pm.patientservice.grpc.BillingServiceGrpcClient;
import com.pm.patientservice.outbox.EventOutbox;
import com.pm.patientservice.mapper.PatientMapper;
import com.pm.patientservice.model.Patient;
import com.pm.patientservice.repository.PatientRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class PatientService {
    private final PatientRepository patientRepository;
    private final BillingServiceGrpcClient billingServiceGrpcClient;
    private final EventOutbox eventOutbox;
    /** Saves a change and its event together. The cache is cleared afterwards, once the change is visible. */
    private final TransactionTemplate transaction;

    public PatientService(PatientRepository patientRepository, BillingServiceGrpcClient billingServiceGrpcClient, EventOutbox eventOutbox, TransactionTemplate transaction) {
        this.patientRepository = patientRepository;
        this.billingServiceGrpcClient = billingServiceGrpcClient;
        this.eventOutbox = eventOutbox;
        this.transaction = transaction;
    }

    @Cacheable(
            value = "patients",
            key = "#page + '-' + #size + '-' + #sort + '-' + #sortField",
            condition = "#search == ''"
    )
    public PagedPatientResponseDTO getPatients(int page, int size, String sort, String sortField, String search) {

        log.info("[REDIS]: Cache miss - fetching from database");

        Pageable pageable = PageRequest.of(page - 1, size,
                sort.equalsIgnoreCase("desc")
                ? Sort.by(sortField).descending()
                : Sort.by(sortField).ascending());

        Page<Patient> patientPage;

        if(search == null || search.isBlank()){
            patientPage= patientRepository.findAll(pageable);
        } else {
            patientPage = patientRepository.findByNameContainingIgnoreCase(search, pageable);
        }

        List<PatientResponseDTO> patientResponseDTOS = patientPage.getContent()
                .stream()
                .map(PatientMapper::toDTO)
                .toList();

        return new PagedPatientResponseDTO(
                patientResponseDTOS,
                patientPage.getNumber() + 1,
                patientPage.getSize(),
                patientPage.getTotalPages(),
                patientPage.getTotalElements()
        );
    }

    public PatientResponseDTO getPatient(UUID id) {
        return PatientMapper.toDTO(findPatient(id));
    }

    @CacheEvict(value = "patients", allEntries = true)
    public PatientResponseDTO createPatient(PatientRequestDTO patientRequestDTO) {
        if (patientRepository.existsByEmailIgnoreCase(patientRequestDTO.getEmail())) {
            throw new EmailAlreadyExistsException("A patient with this email already exists" + patientRequestDTO.getEmail());
        }

        Patient newPatient = transaction.execute(status -> {
            Patient saved = patientRepository.save(PatientMapper.toModel(patientRequestDTO));
            eventOutbox.addPatientCreated(saved);
            return saved;
        });

        log.info("Calling Billing Service for patientId={}", newPatient.getId());

        billingServiceGrpcClient.createBillingAccount(
                newPatient.getId().toString(),
                newPatient.getName(),
                newPatient.getEmail()
        );

        return PatientMapper.toDTO(newPatient);
    }

    @CacheEvict(value = "patients", allEntries = true)
    public PatientResponseDTO updatePatient(UUID id, PatientRequestDTO patientRequestDTO) {

        Patient patient = findPatient(id);

        if (patientRepository.existsByEmailIgnoreCaseAndIdNot(patientRequestDTO.getEmail(), id)) {
            throw new EmailAlreadyExistsException("A patient with this email already exists" + patientRequestDTO.getEmail());
        }

        patient.setName(patientRequestDTO.getName());
        patient.setAddress(patientRequestDTO.getAddress());
        patient.setEmail(patientRequestDTO.getEmail());
        patient.setDateOfBirth(LocalDate.parse(patientRequestDTO.getDateOfBirth()));

        Patient updatedPatient = transaction.execute(status -> {
            Patient saved = patientRepository.save(patient);
            eventOutbox.addPatientUpdated(saved);
            return saved;
        });

        return PatientMapper.toDTO(updatedPatient);
    }

    @CacheEvict(value = "patients", allEntries = true)
    public void deletePatient(UUID id) {
        Patient patient = findPatient(id);
        transaction.executeWithoutResult(status -> {
            patientRepository.delete(patient);
            eventOutbox.addPatientDeleted(id);
        });
    }

    private Patient findPatient(UUID id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new PatientNotFoundException("Patient not found with Id: " + id));
    }
}
