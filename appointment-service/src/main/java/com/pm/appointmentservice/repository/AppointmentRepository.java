package com.pm.appointmentservice.repository;


import com.pm.appointmentservice.model.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
    List<Appointment> findByStartTimeBetween(LocalDateTime from, LocalDateTime to);

    void deleteByPatientId(UUID patientId);

    /** The patient's appointments that overlap the given time. */
    List<Appointment> findByPatientIdAndStartTimeBeforeAndEndTimeAfter(
            UUID patientId, LocalDateTime end, LocalDateTime start);
}
