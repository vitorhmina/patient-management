package com.pm.billingservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BillingAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID patientId;

    @Column(nullable = false, updatable = false)
    private Instant openedAt;

    private Instant closedAt;

    public BillingAccount(UUID patientId) {
        this.patientId = patientId;
        this.openedAt = Instant.now();
    }

    public void close() {
        if (closedAt == null) {
            closedAt = Instant.now();
        }
    }
}
