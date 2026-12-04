package com.pm.analyticsservice.controller;

import com.pm.analyticsservice.dto.DailyRegistrationsDTO;
import com.pm.analyticsservice.repository.PatientRegistrationRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/analytics")
public class AnalyticsController {

    private final PatientRegistrationRepository repository;

    public AnalyticsController(PatientRegistrationRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/new-patients")
    public List<DailyRegistrationsDTO> getNewPatients(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return repository.countByDay(from, to);
    }
}
