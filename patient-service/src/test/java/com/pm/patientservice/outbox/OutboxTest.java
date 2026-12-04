package com.pm.patientservice.outbox;

import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.grpc.BillingServiceGrpcClient;
import com.pm.patientservice.service.PatientService;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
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
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import patient.events.PatientEvent;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Testcontainers
@DirtiesContext // stops the service before its containers
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=update", "grpc.server.port=-1"})
class OutboxTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    @Container
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.3.2");

    @DynamicPropertySource
    static void kafkaAddress(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    private PatientService patientService;
    @Autowired
    private OutboxRepository outboxRepository;
    @MockitoBean
    private BillingServiceGrpcClient billingServiceGrpcClient;

    @Test
    void eventsWaitWhileKafkaIsDownAndAreSentAfterwards() throws Exception {
        String id;
        kafka.getDockerClient().pauseContainerCmd(kafka.getContainerId()).exec();
        try {
            id = patientService.createPatient(new PatientRequestDTO(
                    "Zoe Zimmer", "zoe@example.com", "1 Main Street", "1995-09-09", "2026-01-10")).getId();
            Thread.sleep(2_000);
            assertThat(outboxRepository.count()).isEqualTo(1);
        } finally {
            kafka.getDockerClient().unpauseContainerCmd(kafka.getContainerId()).exec();
        }

        await().atMost(Duration.ofSeconds(90)).until(() -> outboxRepository.count() == 0);
        assertThat(firstEvent("patient.created").getPatientId()).isEqualTo(id);
    }

    private static PatientEvent firstEvent(String topic) throws Exception {
        Map<String, Object> config = Map.of(
                "bootstrap.servers", kafka.getBootstrapServers(), "group.id", "test", "auto.offset.reset", "earliest");
        try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new ByteArrayDeserializer())) {
            consumer.subscribe(List.of(topic));
            return PatientEvent.parseFrom(await().atMost(Duration.ofSeconds(30)).until(
                    () -> consumer.poll(Duration.ofMillis(500)),
                    records -> !records.isEmpty()).iterator().next().value());
        }
    }
}
