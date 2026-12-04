package com.pm.patientservice.outbox;

import io.opentelemetry.context.Scope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;

@Slf4j
@Component
public class OutboxSender {

    private final OutboxRepository outboxRepository;
    private final KafkaTemplate<String, byte[]> kafkaTemplate;

    public OutboxSender(OutboxRepository outboxRepository, KafkaTemplate<String, byte[]> kafkaTemplate) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Sends waiting events, oldest first, and stops at the first failure so the next run starts from there. An event is
     * removed only after Kafka has it, so it can be sent twice but never lost.
     */
    @Scheduled(fixedDelay = 500)
    public void sendWaitingEvents() throws InterruptedException {
        for (OutboxEvent event : outboxRepository.findTop100ByOrderById()) {
            try (Scope ignored = TraceContext.restore(event.getTraceParent()).makeCurrent()) {
                kafkaTemplate.send(event.getTopic(), event.getPayload()).get();
            } catch (ExecutionException | RuntimeException e) {
                log.warn("Kafka is unavailable, event {} will be sent later: {}", event.getId(), e.getMessage());
                return;
            }
            outboxRepository.delete(event);
        }
    }
}
