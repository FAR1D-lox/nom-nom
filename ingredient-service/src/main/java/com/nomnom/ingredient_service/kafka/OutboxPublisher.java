package com.nomnom.ingredient_service.kafka;

import com.nomnom.ingredient_service.entity.OutboxEvent;
import com.nomnom.ingredient_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${app.kafka.topics.ingredient-removed:ingredient-removed-topic}")
    private String ingredientRemovedTopic;

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    public void publishEvent() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case OutboxEvent.INGREDIENT_REMOVED -> ingredientRemovedTopic;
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
