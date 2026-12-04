package com.pm.billingservice.kafka;

import billing.events.BillingAccountEvent;
import com.google.protobuf.InvalidProtocolBufferException;
import com.pm.billingservice.service.BillingAccountService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import patient.events.PatientEvent;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

@Slf4j
@Service
public class KafkaConsumer {

    private final BillingAccountService billingAccountService;

    public KafkaConsumer(BillingAccountService billingAccountService) {
        this.billingAccountService = billingAccountService;
    }

    /** Covers patients whose billing request never arrived, for example because the patient service crashed. */
    @KafkaListener(topics = "patient.created", groupId = "billing-service")
    public void consumePatientCreatedEvent(byte[] event) {
        try {
            billingAccountService.openAccount(UUID.fromString(PatientEvent.parseFrom(event).getPatientId()));
        } catch (InvalidProtocolBufferException e) {
            log.error("Error deserializing PatientEvent {}", e.getMessage());
        }
    }

    @KafkaListener(topics = "patient.deleted", groupId = "billing-service")
    public void consumePatientDeletedEvent(byte[] event) {
        try {
            billingAccountService.closeAccount(UUID.fromString(PatientEvent.parseFrom(event).getPatientId()));
        } catch (InvalidProtocolBufferException e) {
            log.error("Error deserializing PatientEvent {}", e.getMessage());
        }
    }

    @KafkaListener(topics = "billing-account", groupId = "billing-service")
    public void consumeEvent(byte[] event) {
        try {
            BillingAccountEvent billingAccountEvent = BillingAccountEvent.parseFrom(event);

            log.info("Received Billing Account Event: [PatientId={}, PatientName={}, PatientEmail={}]",
                    billingAccountEvent.getPatientId(),
                    billingAccountEvent.getName(),
                    billingAccountEvent.getEmail());

            billingAccountService.openAccount(UUID.fromString(billingAccountEvent.getPatientId()));
        } catch (InvalidProtocolBufferException e) {
            log.error("Error deserializing BillingAccountEvent {}" ,e.getMessage());
        }
    }
}
