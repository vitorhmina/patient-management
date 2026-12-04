package com.pm.analyticsservice;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import patient.events.PatientEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=update")
class AnalyticsServiceApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.3.2");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void countsEachNewPatientOncePerDay() throws Exception {
        UUID repeated = UUID.randomUUID();
        registered(repeated, "2026-03-01T10:00:00Z");
        registered(repeated, "2026-03-01T10:00:00Z");
        registered(UUID.randomUUID(), "2026-03-01T23:59:00Z");
        registered(UUID.randomUUID(), "2026-03-02T00:01:00Z");
        registered(UUID.randomUUID(), "2026-04-01T00:00:00Z");

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                mockMvc.perform(get("/analytics/new-patients?from=2026-03-01&to=2026-03-31"))
                        .andExpect(content().json("""
                                [{"day":"2026-03-01","newPatients":2},{"day":"2026-03-02","newPatients":1}]
                                """)));
    }

    private static void registered(UUID patientId, String time) throws Exception {
        byte[] event = PatientEvent.newBuilder().setPatientId(patientId.toString()).build().toByteArray();
        Map<String, Object> config = Map.of("bootstrap.servers", kafka.getBootstrapServers());
        try (var producer = new KafkaProducer<>(config, new StringSerializer(), new ByteArraySerializer())) {
            producer.send(new ProducerRecord<>("patient.created", null, Instant.parse(time).toEpochMilli(), null, event)).get();
        }
    }
}
