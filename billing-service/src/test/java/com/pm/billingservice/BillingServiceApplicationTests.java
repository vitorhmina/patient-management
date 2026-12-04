package com.pm.billingservice;

import billing.BillingRequest;
import billing.BillingResponse;
import billing.events.BillingAccountEvent;
import com.pm.billingservice.grpc.BillingGrpcService;
import com.pm.billingservice.model.BillingAccount;
import com.pm.billingservice.repository.BillingAccountRepository;
import com.pm.billingservice.service.BillingAccountService;
import io.grpc.stub.StreamObserver;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import patient.events.PatientEvent;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@Testcontainers
@SpringBootTest(properties = {"grpc.server.port=0", "spring.jpa.hibernate.ddl-auto=update"})
class BillingServiceApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.3.2");

    @Autowired
    private BillingGrpcService grpcService;
    @Autowired
    private BillingAccountService accountService;
    @Autowired
    private BillingAccountRepository repository;

    @BeforeEach
    void removeAccounts() {
        repository.deleteAll();
    }

    @Test
    void eachPatientGetsTheirOwnAccountOverGrpc() {
        UUID first = UUID.randomUUID();

        String account = openOverGrpc(first);

        assertThat(accountService.findAccount(first).orElseThrow().getId()).hasToString(account);
        assertThat(openOverGrpc(first)).isEqualTo(account);
        assertThat(openOverGrpc(UUID.randomUUID())).isNotEqualTo(account);
    }

    @Test
    void opensAccountsForRequestsQueuedOnKafka() throws Exception {
        UUID patientId = UUID.randomUUID();

        send("billing-account", BillingAccountEvent.newBuilder().setPatientId(patientId.toString()).build().toByteArray());

        await().atMost(Duration.ofSeconds(30)).until(() -> accountService.findAccount(patientId).isPresent());
    }

    @Test
    void opensAccountsForNewPatientsWithoutABillingRequest() throws Exception {
        UUID patientId = UUID.randomUUID();

        send("patient.created", PatientEvent.newBuilder().setPatientId(patientId.toString()).build().toByteArray());

        await().atMost(Duration.ofSeconds(30)).until(() -> accountService.findAccount(patientId).isPresent());
    }

    @Test
    void closesTheAccountWhenThePatientIsDeleted() throws Exception {
        UUID patientId = UUID.randomUUID();
        String account = openOverGrpc(patientId);

        send("patient.deleted", PatientEvent.newBuilder().setPatientId(patientId.toString()).build().toByteArray());

        await().atMost(Duration.ofSeconds(30))
                .until(() -> accountService.findAccount(patientId).orElseThrow().getClosedAt() != null);
        assertThat(openOverGrpc(patientId)).isEqualTo(account);
    }

    @Test
    void simultaneousRequestsForOnePatientOpenOneAccount() throws Exception {
        UUID patientId = UUID.randomUUID();
        Callable<BillingAccount> request = () -> accountService.openAccount(patientId);

        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<BillingAccount> result : executor.invokeAll(Collections.nCopies(8, request))) {
                assertThat(result.get().getPatientId()).isEqualTo(patientId);
            }
        }

        assertThat(repository.count()).isEqualTo(1);
    }

    @SuppressWarnings("unchecked")
    private String openOverGrpc(UUID patientId) {
        StreamObserver<BillingResponse> observer = mock(StreamObserver.class);
        grpcService.createBillingAccount(BillingRequest.newBuilder().setPatientId(patientId.toString()).build(), observer);

        ArgumentCaptor<BillingResponse> response = ArgumentCaptor.forClass(BillingResponse.class);
        verify(observer).onNext(response.capture());
        return response.getValue().getAccountId();
    }

    private static void send(String topic, byte[] event) throws Exception {
        Map<String, Object> config = Map.of("bootstrap.servers", kafka.getBootstrapServers());
        try (var producer = new KafkaProducer<>(config, new StringSerializer(), new ByteArraySerializer())) {
            producer.send(new ProducerRecord<>(topic, event)).get();
        }
    }
}
