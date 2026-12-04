package com.pm.patientservice.kafka;

import billing.events.BillingAccountEvent;
import com.pm.patientservice.model.Patient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import patient.events.PatientEvent;

import java.util.UUID;

@Slf4j
@Service
public class KafkaProducer {

    private final KafkaTemplate<String, byte[]> kafkaTemplate;

    public KafkaProducer(KafkaTemplate<String, byte[]> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void sendPatientCreatedEvent(Patient patient) {
        PatientEvent event = PatientEvent.newBuilder()
                .setPatientId(patient.getId().toString())
                .setName(patient.getName())
                .setEmail(patient.getEmail())
                .build();

        try {
            kafkaTemplate.send("patient.created", event.toByteArray()).get();
            log.info("Kafka event sent successfully for patientId={}", patient.getId());
        } catch (Exception e) {
            log.error("Error sending PatientCreated event: {}", event);
        }
    }

    public void sendPatientUpdatedEvent(Patient patient) {
        PatientEvent event = PatientEvent.newBuilder()
                .setPatientId(patient.getId().toString())
                .setName(patient.getName())
                .setEmail(patient.getEmail())
                .build();

        try {
            kafkaTemplate.send("patient.updated", event.toByteArray()).get();
        } catch (Exception e) {
            log.error("Error sending PatientUpdated event: {}", event);
        }
    }

    public void sendPatientDeletedEvent(UUID patientId) {
        PatientEvent event = PatientEvent.newBuilder().setPatientId(patientId.toString()).build();

        try {
            kafkaTemplate.send("patient.deleted", event.toByteArray()).get();
        } catch (Exception e) {
            log.error("Error sending PatientDeleted event: {}", event);
        }
    }

    public void sendBillingAccountEvent(String patientId, String name, String email){
        BillingAccountEvent event = BillingAccountEvent.newBuilder()
                .setPatientId(patientId)
                .setName(name)
                .setEmail(email)
                .setEventType("BILLING_ACCOUNT_CREATE_REQUESTED")
                .build();

        try {
            kafkaTemplate.send("billing-account", event.toByteArray());
        } catch (Exception e) {
            log.error("Error sending BillingAccountCreated event: {}", e.getMessage());
        }
    }
}
