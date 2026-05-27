package com.pm.appointmentservice.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cached_patient")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CachedPatient {

    @Id
    private UUID id;
    private String fullName;
    private String email;
    private Instant updatedAt;
}
