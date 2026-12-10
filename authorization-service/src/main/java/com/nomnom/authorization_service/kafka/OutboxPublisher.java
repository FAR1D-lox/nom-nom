package com.nomnom.authorization_service.kafka;

import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private static final long OUTBOX_POLL_INTERVAL_MS = 1_000;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    private static final String USER_REGISTERED_TOPIC = "user-registered-topic";

    @Scheduled(fixedDelay = OUTBOX_POLL_INTERVAL_MS)
    public void publishEvent() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case OutboxEvent.USER_REGISTERED -> USER_REGISTERED_TOPIC;
                    default -> throw new IllegalArgumentException(
                            "Unknown event type: " + event.getEventType()
                    );
                };

                kafkaTemplate.send(topic,
                        event.getAggregateId().toString(),
                        event.getPayload()
                ).get();

                event.setPublishedAt(Instant.now());
                repository.save(event);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Outbox publishing interrupted", e);
                return;
            } catch (Exception e) {
                log.error("Failed to publish outbox event with id = {}",
                        event.getId(),
                        e);
            }
        }
    }
}
