package com.pm.appointmentservice;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the service with a real database and Kafka, set up as in docker-compose.yml. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/sample-data")
class AppointmentServiceApplicationTests {

    private static final String JOHN = "123e4567-e89b-12d3-a456-426614174000";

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
    @Autowired
    private MockMvc mockMvc;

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

    @Test
    void appointmentsCanBeBookedChangedAndCancelled() throws Exception {
        String created = mockMvc.perform(json(post("/appointments"), JOHN, "2099-05-20T10:00:00", "2099-05-20T10:30:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.patientName").value("John Doe"))
                .andReturn().getResponse().getContentAsString();
        String path = "/appointments/" + JsonPath.read(created, "$.id");

        mockMvc.perform(json(post("/appointments"), JOHN, "2099-05-20T10:15:00", "2099-05-20T10:45:00"))
                .andExpect(status().isConflict());
        mockMvc.perform(json(put(path), JOHN, "2099-05-20T10:15:00", "2099-05-20T10:45:00"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/appointments?from=2099-05-20T00:00:00&to=2099-05-21T00:00:00"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].startTime").value("2099-05-20T10:15:00"));

        mockMvc.perform(delete(path)).andExpect(status().isNoContent());
        mockMvc.perform(delete(path)).andExpect(status().isNotFound());
    }

    @Test
    void impossibleAppointmentsAreRejected() throws Exception {
        mockMvc.perform(json(post("/appointments"), JOHN, "2020-05-20T10:00:00", "2020-05-20T10:30:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.startTime").value("startTime must be in the future"));
        mockMvc.perform(json(post("/appointments"), JOHN, "2099-05-20T10:00:00", "2099-05-20T09:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("endTime must be after startTime"));
        mockMvc.perform(json(post("/appointments"), UUID.randomUUID().toString(), "2099-05-20T10:00:00", "2099-05-20T10:30:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Patient not found"));
    }

    @Test
    void deletedPatientsLoseTheirAppointmentsAndStayDeleted() throws Exception {
        UUID id = UUID.randomUUID();
        send("patient.created", event(id, "Zoe Zimmer"));
        awaitName(id, "Zoe Zimmer");
        mockMvc.perform(json(post("/appointments"), id.toString(), "2099-06-01T10:00:00", "2099-06-01T10:30:00"))
                .andExpect(status().isCreated());

        send("patient.deleted", event(id, ""));
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                mockMvc.perform(get("/appointments?from=2099-06-01T00:00:00&to=2099-06-02T00:00:00"))
                        .andExpect(jsonPath("$.length()").value(0)));

        // An older event that arrives late doesn't bring the patient back
        UUID next = UUID.randomUUID();
        send("patient.updated", event(id, "Zoe Zimmer"));
        send("patient.updated", event(next, "Next Patient"));
        awaitName(next, "Next Patient");
        mockMvc.perform(json(post("/appointments"), id.toString(), "2099-06-01T10:00:00", "2099-06-01T10:30:00"))
                .andExpect(status().isBadRequest());
    }

    private static MockHttpServletRequestBuilder json(
            MockHttpServletRequestBuilder request, String patientId, String start, String end) {
        return request.contentType(MediaType.APPLICATION_JSON).content("""
                {"patientId":"%s","startTime":"%s","endTime":"%s","reason":"Check-up"}
                """.formatted(patientId, start, end));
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
