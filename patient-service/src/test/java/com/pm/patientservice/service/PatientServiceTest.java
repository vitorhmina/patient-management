package com.pm.patientservice.service;

import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.exception.EmailAlreadyExistsException;
import com.pm.patientservice.exception.PatientNotFoundException;
import com.pm.patientservice.grpc.BillingServiceGrpcClient;
import com.pm.patientservice.outbox.EventOutbox;
import com.pm.patientservice.model.Patient;
import com.pm.patientservice.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    private static final UUID ID = UUID.randomUUID();

    @Mock
    private PatientRepository patientRepository;
    @Mock
    private BillingServiceGrpcClient billingServiceGrpcClient;
    @Mock
    private EventOutbox eventOutbox;
    @Spy
    private TransactionTemplate transaction = new TransactionTemplate(mock(PlatformTransactionManager.class));
    @InjectMocks
    private PatientService patientService;

    @Test
    void createOpensBillingAccountAndPublishesEvent() {
        Patient saved = patient();
        when(patientRepository.save(any())).thenReturn(saved);

        PatientResponseDTO response = patientService.createPatient(request("Zoe Zimmer"));

        assertThat(response.getId()).isEqualTo(ID.toString());
        verify(billingServiceGrpcClient).createBillingAccount(ID.toString(), "Zoe Zimmer", "zoe@example.com");
        verify(eventOutbox).addPatientCreated(saved);
    }

    @Test
    void createRejectsEmailThatIsAlreadyUsed() {
        when(patientRepository.existsByEmailIgnoreCase("zoe@example.com")).thenReturn(true);

        assertThatThrownBy(() -> patientService.createPatient(request("Zoe Zimmer")))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verify(patientRepository, never()).save(any());
        verifyNoInteractions(billingServiceGrpcClient, eventOutbox);
    }

    @Test
    void updateSavesChangesAndPublishesEvent() {
        Patient existing = patient();
        when(patientRepository.findById(ID)).thenReturn(Optional.of(existing));
        when(patientRepository.save(existing)).thenReturn(existing);

        PatientResponseDTO response = patientService.updatePatient(ID, request("Zoe Renamed"));

        assertThat(response.getName()).isEqualTo("Zoe Renamed");
        verify(eventOutbox).addPatientUpdated(existing);
    }

    @Test
    void deleteTellsTheOtherServices() {
        Patient existing = patient();
        when(patientRepository.findById(ID)).thenReturn(Optional.of(existing));

        patientService.deletePatient(ID);

        verify(patientRepository).delete(existing);
        verify(eventOutbox).addPatientDeleted(ID);
    }

    @Test
    void updateRejectsUnknownPatient() {
        when(patientRepository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> patientService.updatePatient(ID, request("Zoe Zimmer")))
                .isInstanceOf(PatientNotFoundException.class);
    }

    @Test
    void firstPageForClientsIsPageZeroInTheDatabase() {
        PageRequest expected = PageRequest.of(0, 10, Sort.by("name").descending());
        when(patientRepository.findAll(expected)).thenReturn(Page.empty(expected));

        assertThat(patientService.getPatients(1, 10, "desc", "name", "").getPage()).isEqualTo(1);
    }

    private static Patient patient() {
        return Patient.builder()
                .id(ID)
                .name("Zoe Zimmer")
                .email("zoe@example.com")
                .address("1 Main Street")
                .dateOfBirth(LocalDate.of(1995, 9, 9))
                .registeredDate(LocalDate.of(2026, 1, 10))
                .build();
    }

    private static PatientRequestDTO request(String name) {
        return new PatientRequestDTO(name, "zoe@example.com", "1 Main Street", "1995-09-09", "2026-01-10");
    }
}
