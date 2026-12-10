package com.nomnom.recipe_service.kafka;

import com.nomnom.RecipeEvent;
import com.nomnom.recipe_service.entity.OutboxEvent;
import com.nomnom.recipe_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private static final long OUTBOX_POLL_INTERVAL_MS = 1_000;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    private static final String RECIPE_ADDED_TOPIC = "recipe-added-topic";
    private static final String RECIPE_REMOVED_TOPIC = "recipe-removed-topic";
    private static final String RECIPE_BANNED_TOPIC = "recipe-banned-topic";
    private static final String RECIPE_UNBANNED_TOPIC = "recipe-unbanned-topic";

    @Scheduled(fixedDelay = OUTBOX_POLL_INTERVAL_MS)
    public void publishedEvent() {

        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();

        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case OutboxEvent.RECIPE_ADDED -> RECIPE_ADDED_TOPIC;
                    case OutboxEvent.RECIPE_REMOVED -> RECIPE_REMOVED_TOPIC;
                    case OutboxEvent.RECIPE_BANNED -> RECIPE_BANNED_TOPIC;
                    case OutboxEvent.RECIPE_UNBANNED -> RECIPE_UNBANNED_TOPIC;
                    default -> throw new IllegalArgumentException(
                            "Unknown event type: " + event.getEventType());
                };

                RecipeEvent recipe = new RecipeEvent(event.getAggregateId());
                String payload = objectMapper.writeValueAsString(recipe);
                kafkaTemplate.send(topic, event.getAggregateId().toString(), payload).get();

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
