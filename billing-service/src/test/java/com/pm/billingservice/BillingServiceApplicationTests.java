package com.pm.billingservice;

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
import billing.events.BillingAccountEvent;

import java.time.Duration;
import java.util.Map;

import static org.awaitility.Awaitility.await;

@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(properties = "grpc.server.port=0")
class BillingServiceApplicationTests {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.3.2");

    @Test
    void receivesBillingRequestsQueuedOnKafka(CapturedOutput output) throws Exception {
        send("billing-account", BillingAccountEvent.newBuilder().setPatientId("patient-1").build().toByteArray());

        await().atMost(Duration.ofSeconds(30))
                .until(() -> output.getOut().contains("Received Billing Account Event: [PatientId=patient-1"));
    }

    private static void send(String topic, byte[] event) throws Exception {
        Map<String, Object> config = Map.of("bootstrap.servers", kafka.getBootstrapServers());
        try (var producer = new KafkaProducer<>(config, new StringSerializer(), new ByteArraySerializer())) {
            producer.send(new ProducerRecord<>(topic, event)).get();
        }
    }
}
