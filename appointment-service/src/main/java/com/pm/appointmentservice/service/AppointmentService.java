package com.pm.appointmentservice.service;

import com.pm.appointmentservice.dto.AppointmentRequestDTO;
import com.pm.appointmentservice.dto.AppointmentResponseDTO;
import com.pm.appointmentservice.exception.AppointmentConflictException;
import com.pm.appointmentservice.exception.AppointmentNotFoundException;
import com.pm.appointmentservice.model.Appointment;
import com.pm.appointmentservice.model.CachedPatient;
import com.pm.appointmentservice.repository.AppointmentRepository;
import com.pm.appointmentservice.repository.CachedPatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final CachedPatientRepository cachedPatientRepository;

    public AppointmentService(AppointmentRepository appointmentRepository, CachedPatientRepository cachedPatientRepository){
        this.appointmentRepository=appointmentRepository;
        this.cachedPatientRepository=cachedPatientRepository;
    }

    public List<AppointmentResponseDTO> getAppointmentByDateRange(LocalDateTime from, LocalDateTime to){
        return appointmentRepository.findByStartTimeBetween(from, to).stream()
                .map(this::toDTO)
                .toList();
    }

    public AppointmentResponseDTO createAppointment(AppointmentRequestDTO request) {
        if (!cachedPatientRepository.existsByIdAndDeletedAtIsNull(request.patientId())) {
            throw new IllegalArgumentException("Patient not found");
        }
        checkTime(request, null);

        return toDTO(appointmentRepository.save(Appointment.builder()
                .patientId(request.patientId())
                .startTime(request.startTime())
                .endTime(request.endTime())
                .reason(request.reason())
                .build()));
    }

    public AppointmentResponseDTO updateAppointment(UUID id, AppointmentRequestDTO request) {
        Appointment appointment = findAppointment(id);
        if (!appointment.getPatientId().equals(request.patientId())) {
            throw new IllegalArgumentException("An appointment can't be moved to another patient");
        }
        checkTime(request, id);

        appointment.change(request.startTime(), request.endTime(), request.reason());
        return toDTO(appointmentRepository.save(appointment));
    }

    public void cancelAppointment(UUID id) {
        appointmentRepository.delete(findAppointment(id));
    }

    @Transactional
    public void removePatient(UUID patientId) {
        appointmentRepository.deleteByPatientId(patientId);
        cachedPatientRepository.save(CachedPatient.builder().id(patientId).deletedAt(Instant.now()).build());
    }

    private Appointment findAppointment(UUID id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found"));
    }

    private void checkTime(AppointmentRequestDTO request, UUID changedAppointment) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
        boolean overlaps = appointmentRepository.findByPatientIdAndStartTimeBeforeAndEndTimeAfter(
                        request.patientId(), request.endTime(), request.startTime()).stream()
                .anyMatch(other -> !other.getId().equals(changedAppointment));
        if (overlaps) {
            throw new AppointmentConflictException("The patient already has an appointment at that time");
        }
    }

    private AppointmentResponseDTO toDTO(Appointment appointment) {
        String name = cachedPatientRepository.findById(appointment.getPatientId())
                .map(CachedPatient::getFullName)
                .orElse("Unknown");

        AppointmentResponseDTO appointmentResponseDTO = new AppointmentResponseDTO();
        appointmentResponseDTO.setId(appointment.getId());
        appointmentResponseDTO.setPatientId(appointment.getPatientId());
        appointmentResponseDTO.setStartTime(appointment.getStartTime());
        appointmentResponseDTO.setEndTime(appointment.getEndTime());
        appointmentResponseDTO.setReason(appointment.getReason());
        appointmentResponseDTO.setVersion(appointment.getVersion());
        appointmentResponseDTO.setPatientName(name);
        return appointmentResponseDTO;
    }
}
