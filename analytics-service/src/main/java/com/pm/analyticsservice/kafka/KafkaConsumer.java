package com.pm.analyticsservice.kafka;

import com.google.protobuf.InvalidProtocolBufferException;
import com.pm.analyticsservice.model.PatientRegistration;
import com.pm.analyticsservice.repository.PatientRegistrationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;
import patient.events.PatientEvent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

@Slf4j
@Service
public class KafkaConsumer {

    private final PatientRegistrationRepository repository;

    public KafkaConsumer(PatientRegistrationRepository repository) {
        this.repository = repository;
    }

    @KafkaListener(topics = "patient.created", groupId = "analytics-service")
    public void consumeEvent(@Payload byte[] event, @Header(KafkaHeaders.RECEIVED_TIMESTAMP) long sentAt) {
        try {
            UUID patientId = UUID.fromString(PatientEvent.parseFrom(event).getPatientId());
            LocalDate day = LocalDate.ofInstant(Instant.ofEpochMilli(sentAt), ZoneOffset.UTC);

            repository.save(new PatientRegistration(patientId, day));
            log.info("Counted new patient {} on {}", patientId, day);
        } catch (InvalidProtocolBufferException e) {
            log.error("Error deserializing event {}", e.getMessage());
        }
    }
}
