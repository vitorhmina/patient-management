package com.pm.patientservice;

import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.exception.EmailAlreadyExistsException;
import com.pm.patientservice.outbox.EventOutbox;
import com.pm.patientservice.model.Patient;
import com.pm.patientservice.repository.PatientRepository;
import com.pm.patientservice.service.PatientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

/** Runs the service with a real database and a billing service that accepts connections but never answers. */
@Testcontainers
@DirtiesContext // stops the service before its containers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=update",
        "spring.sql.init.mode=always",
        "grpc.server.port=-1"
})
class PatientServiceApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private static final ServerSocket silentBillingService = openSocket();

    @DynamicPropertySource
    static void billingAddress(DynamicPropertyRegistry registry) {
        registry.add("billing.service.grpc.port", silentBillingService::getLocalPort);
    }

    @Autowired
    private PatientService patientService;
    @Autowired
    private PatientRepository patientRepository;
    @MockitoBean
    private EventOutbox eventOutbox;

    @Test
    void patientIsCreatedAndBillingIsQueuedWhenBillingDoesNotAnswer() {
        Instant start = Instant.now();
        PatientResponseDTO created = patientService.createPatient(new PatientRequestDTO(
                "Zoe Zimmer", "zoe@example.com", "1 Main Street", "1995-09-09", "2026-01-10"));

        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(10));
        assertThat(patientRepository.existsById(UUID.fromString(created.getId()))).isTrue();
        verify(eventOutbox).addBillingRequest(created.getId(), "Zoe Zimmer", "zoe@example.com");
    }

    @Test
    void sameEmailInAnotherCaseIsADuplicate() {
        Patient saved = patientRepository.save(Patient.builder()
                .name("Max Miller")
                .email("Max@Example.com")
                .address("1 Main Street")
                .dateOfBirth(LocalDate.of(1995, 9, 9))
                .registeredDate(LocalDate.of(2026, 1, 10))
                .build());

        assertThat(saved.getEmail()).isEqualTo("max@example.com");
        assertThatThrownBy(() -> patientService.createPatient(new PatientRequestDTO(
                "Max Miller", "MAX@example.com", "1 Main Street", "1995-09-09", "2026-01-10")))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    private static ServerSocket openSocket() {
        try {
            return new ServerSocket(0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
