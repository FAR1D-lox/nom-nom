package com.nomnom.comment_service.kafka;

import com.nomnom.comment_service.entity.OutboxEvent;
import com.nomnom.comment_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class OutboxPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final OutboxEventRepository repository;

    private static final String COMMENT_ADDED_TOPIC = "comment-added-topic";
    private static final String COMMENT_REMOVED_TOPIC = "comment-removed-topic";

    @Scheduled(fixedDelay = 1000)
    public void publishedEvent() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();

        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case "COMMENT_ADDED" -> COMMENT_ADDED_TOPIC;
                    case "COMMENT_REMOVED" -> COMMENT_REMOVED_TOPIC;
                    default -> throw new IllegalArgumentException(
                            "Unknown event type: " + event.getEventType());
                };
                kafkaTemplate.send(
                        topic,
                        event.getAggregateId().toString(),
                        event.getPayload()
                ).get();

                event.setPublishedAt(Instant.now());
                repository.save(event);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Outbox publishing interrupted", e);
            } catch (Exception e) {
                log.error("Failed to publish outbox with id = {}", event.getId(), e);
            }
        }
    }

}
