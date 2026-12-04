package com.pm.patientservice;

import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.kafka.KafkaProducer;
import com.pm.patientservice.repository.PatientRepository;
import com.pm.patientservice.service.PatientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/** Runs the service with a real database and no billing service. */
@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=update",
        "spring.sql.init.mode=always",
        "grpc.server.port=-1",
        "billing.service.grpc.port=1"
})
class PatientServiceApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private PatientService patientService;
    @Autowired
    private PatientRepository patientRepository;
    @MockitoBean
    private KafkaProducer kafkaProducer;

    @Test
    void patientIsCreatedAndBillingIsQueuedWhenBillingIsDown() {
        PatientResponseDTO created = patientService.createPatient(new PatientRequestDTO(
                "Zoe Zimmer", "zoe@example.com", "1 Main Street", "1995-09-09", "2026-01-10"));

        assertThat(patientRepository.existsById(UUID.fromString(created.getId()))).isTrue();
        verify(kafkaProducer).sendBillingAccountEvent(created.getId(), "Zoe Zimmer", "zoe@example.com");
    }
}
