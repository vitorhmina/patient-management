package com.pm.patientservice.cache;

import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.grpc.BillingServiceGrpcClient;
import com.pm.patientservice.outbox.EventOutbox;
import com.pm.patientservice.service.PatientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@DirtiesContext // stops the service before its containers
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=update", "grpc.server.port=-1"})
class PatientCacheTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);

    @Autowired
    private PatientService patientService;
    @MockitoBean
    private BillingServiceGrpcClient billingServiceGrpcClient;
    @MockitoBean
    private EventOutbox eventOutbox;

    @Test
    void patientListShowsEveryChangeStraightAway() {
        assertThat(listedNames()).isEmpty();

        UUID id = UUID.fromString(patientService.createPatient(request("Zoe Zimmer")).getId());
        assertThat(listedNames()).containsExactly("Zoe Zimmer");

        patientService.updatePatient(id, request("Zoe Renamed"));
        assertThat(listedNames()).containsExactly("Zoe Renamed");

        patientService.deletePatient(id);
        assertThat(listedNames()).isEmpty();
    }

    private List<String> listedNames() {
        return patientService.getPatients(1, 10, "asc", "name", "").getPatients().stream()
                .map(PatientResponseDTO::getName)
                .toList();
    }

    private static PatientRequestDTO request(String name) {
        return new PatientRequestDTO(name, "zoe@example.com", "1 Main Street", "1995-09-09", "2026-01-10");
    }
}
