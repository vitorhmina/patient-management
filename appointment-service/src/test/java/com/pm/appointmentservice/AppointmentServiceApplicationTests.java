package com.pm.appointmentservice;

import com.pm.appointmentservice.model.CachedPatient;
import com.pm.appointmentservice.repository.AppointmentRepository;
import com.pm.appointmentservice.repository.CachedPatientRepository;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import patient.events.PatientEvent;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Runs the service with a real database and Kafka, set up as in docker-compose.yml. */
@Testcontainers
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=update", "spring.sql.init.mode=always"})
class AppointmentServiceApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.3.2");

    @Autowired
    private AppointmentRepository appointmentRepository;
    @Autowired
    private CachedPatientRepository cachedPatientRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void startsWithSampleAppointments() {
        assertThat(appointmentRepository.count()).isPositive();
    }

    @Test
    void keepsItsCopyOfPatientNamesUpToDate() throws Exception {
        UUID id = UUID.randomUUID();

        send("patient.created", event(id, "Zoe Zimmer"));
        awaitName(id, "Zoe Zimmer");

        send("patient.updated", event(id, "Zoe Renamed"));
        awaitName(id, "Zoe Renamed");
    }

    @Test
    void keepsEventsThatArriveWhileTheDatabaseIsFailing() throws Exception {
        UUID id = UUID.randomUUID();
        send("patient.created", event(id, "Zoe Zimmer"));
        awaitName(id, "Zoe Zimmer");

        jdbcTemplate.execute("alter table cached_patient rename to unavailable");
        try {
            send("patient.updated", event(id, "Zoe Renamed"));
            Thread.sleep(3_000);
        } finally {
            jdbcTemplate.execute("alter table unavailable rename to cached_patient");
        }

        awaitName(id, "Zoe Renamed");
    }

    private void awaitName(UUID id, String name) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(cachedPatientRepository.findById(id).map(CachedPatient::getFullName)).contains(name));
    }

    private static byte[] event(UUID id, String name) {
        return PatientEvent.newBuilder()
                .setPatientId(id.toString())
                .setName(name)
                .setEmail("zoe@example.com")
                .build()
                .toByteArray();
    }

    private static void send(String topic, byte[] event) throws Exception {
        Map<String, Object> config = Map.of("bootstrap.servers", kafka.getBootstrapServers());
        try (var producer = new KafkaProducer<>(config, new StringSerializer(), new ByteArraySerializer())) {
            producer.send(new ProducerRecord<>(topic, event)).get();
        }
    }
}
