package com.pm.analyticsservice;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import patient.events.PatientEvent;

import java.time.Duration;
import java.util.Map;

import static org.awaitility.Awaitility.await;

@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest
class AnalyticsServiceApplicationTests {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.3.2");

    @Test
    void receivesCreatedAndUpdatedPatients(CapturedOutput output) throws Exception {
        send("patient.created", PatientEvent.newBuilder().setPatientId("created-1").build().toByteArray());
        send("patient.updated", PatientEvent.newBuilder().setPatientId("updated-1").build().toByteArray());

        await().atMost(Duration.ofSeconds(30)).until(() ->
                output.getOut().contains("PatientId=created-1") && output.getOut().contains("PatientId=updated-1"));
    }

    private static void send(String topic, byte[] event) throws Exception {
        Map<String, Object> config = Map.of("bootstrap.servers", kafka.getBootstrapServers());
        try (var producer = new KafkaProducer<>(config, new StringSerializer(), new ByteArraySerializer())) {
            producer.send(new ProducerRecord<>(topic, event)).get();
        }
    }
}
