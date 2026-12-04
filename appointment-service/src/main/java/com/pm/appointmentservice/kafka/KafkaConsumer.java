package com.pm.appointmentservice.kafka;

import com.google.protobuf.InvalidProtocolBufferException;
import com.pm.appointmentservice.model.CachedPatient;
import com.pm.appointmentservice.repository.CachedPatientRepository;
import com.pm.appointmentservice.service.AppointmentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import patient.events.PatientEvent;

import java.time.Instant;
import java.util.UUID;

@Service
@Slf4j
public class KafkaConsumer {

    private final CachedPatientRepository cachedPatientRepository;

    private final AppointmentService appointmentService;

    public KafkaConsumer(CachedPatientRepository cachedPatientRepository, AppointmentService appointmentService) {
        this.cachedPatientRepository = cachedPatientRepository;
        this.appointmentService = appointmentService;
    }

    @KafkaListener(topics = "patient.deleted", groupId = "appointment-service")
    public void consumeDeletedEvent(byte[] event) {
        try {
            appointmentService.removePatient(UUID.fromString(PatientEvent.parseFrom(event).getPatientId()));
        } catch (InvalidProtocolBufferException e) {
            log.error("Error deserializing Patient Event: {}", e.getMessage());
        }
    }

    @KafkaListener(topics = {"patient.created", "patient.updated"}, groupId = "appointment-service")
    public void consumeEvent(byte[] event){
        try {
            PatientEvent patientEvent = PatientEvent.parseFrom(event);

            log.info("Received Patient Event: {}", patientEvent.toString());

            UUID patientId = UUID.fromString(patientEvent.getPatientId());
            if (cachedPatientRepository.existsByIdAndDeletedAtIsNotNull(patientId)) {
                return;
            }

            CachedPatient cachedPatient = new CachedPatient();
            cachedPatient.setId(patientId);
            cachedPatient.setFullName(patientEvent.getName());
            cachedPatient.setEmail(patientEvent.getEmail());
            cachedPatient.setUpdatedAt(Instant.now());

            cachedPatientRepository.save(cachedPatient);
        }catch (InvalidProtocolBufferException e) {
            log.error("Error deserializing Patient Event: {}", e.getMessage());
        }
    }
}
