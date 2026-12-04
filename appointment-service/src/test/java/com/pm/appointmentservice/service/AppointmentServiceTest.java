package com.pm.appointmentservice.service;

import com.pm.appointmentservice.dto.AppointmentResponseDTO;
import com.pm.appointmentservice.model.Appointment;
import com.pm.appointmentservice.model.CachedPatient;
import com.pm.appointmentservice.repository.AppointmentRepository;
import com.pm.appointmentservice.repository.CachedPatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    private static final LocalDateTime FROM = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static final LocalDateTime TO = FROM.plusMonths(1);

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private CachedPatientRepository cachedPatientRepository;
    @InjectMocks
    private AppointmentService appointmentService;

    @Test
    void addsPatientNamesAndMarksMissingOnesAsUnknown() {
        UUID known = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        when(appointmentRepository.findByStartTimeBetween(FROM, TO))
                .thenReturn(List.of(appointmentFor(known), appointmentFor(missing)));
        when(cachedPatientRepository.findById(known))
                .thenReturn(Optional.of(CachedPatient.builder().id(known).fullName("Zoe Zimmer").build()));
        when(cachedPatientRepository.findById(missing)).thenReturn(Optional.empty());

        assertThat(appointmentService.getAppointmentByDateRange(FROM, TO))
                .extracting(AppointmentResponseDTO::getPatientName)
                .containsExactly("Zoe Zimmer", "Unknown");
    }

    private static Appointment appointmentFor(UUID patientId) {
        return Appointment.builder().id(UUID.randomUUID()).patientId(patientId).startTime(FROM).build();
    }
}
