package com.pm.analyticsservice.repository;

import com.pm.analyticsservice.dto.DailyRegistrationsDTO;
import com.pm.analyticsservice.model.PatientRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PatientRegistrationRepository extends JpaRepository<PatientRegistration, UUID> {

    @Query("""
            select new com.pm.analyticsservice.dto.DailyRegistrationsDTO(r.registeredOn, count(r))
            from PatientRegistration r
            where r.registeredOn between :from and :to
            group by r.registeredOn
            order by r.registeredOn
            """)
    List<DailyRegistrationsDTO> countByDay(LocalDate from, LocalDate to);
}
