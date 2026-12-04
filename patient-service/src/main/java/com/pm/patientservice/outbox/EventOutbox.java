package com.pm.patientservice.outbox;

import billing.events.BillingAccountEvent;
import com.pm.patientservice.model.Patient;
import org.springframework.stereotype.Service;
import patient.events.PatientEvent;

import java.util.UUID;

/**
 * Saves events in the database instead of sending them straight to Kafka. Saved in the same transaction as the change
 * they describe, they can't get lost while Kafka is down. {@link OutboxSender} sends them.
 */
@Service
public class EventOutbox {

    private final OutboxRepository outboxRepository;

    public EventOutbox(OutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    public void addPatientCreated(Patient patient) {
        add("patient.created", toEvent(patient));
    }

    public void addPatientUpdated(Patient patient) {
        add("patient.updated", toEvent(patient));
    }

    public void addPatientDeleted(UUID patientId) {
        add("patient.deleted", PatientEvent.newBuilder().setPatientId(patientId.toString()).build().toByteArray());
    }

    public void addBillingRequest(String patientId, String name, String email) {
        add("billing-account", BillingAccountEvent.newBuilder()
                .setPatientId(patientId)
                .setName(name)
                .setEmail(email)
                .setEventType("BILLING_ACCOUNT_CREATE_REQUESTED")
                .build()
                .toByteArray());
    }

    private void add(String topic, byte[] payload) {
        outboxRepository.save(new OutboxEvent(topic, payload, TraceContext.current()));
    }

    private static byte[] toEvent(Patient patient) {
        return PatientEvent.newBuilder()
                .setPatientId(patient.getId().toString())
                .setName(patient.getName())
                .setEmail(patient.getEmail())
                .build()
                .toByteArray();
    }
}
