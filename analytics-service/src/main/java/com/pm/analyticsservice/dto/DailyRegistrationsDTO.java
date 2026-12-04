package com.pm.analyticsservice.dto;

import java.time.LocalDate;

public record DailyRegistrationsDTO(LocalDate day, long newPatients) {
}
