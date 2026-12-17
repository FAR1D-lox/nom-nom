package com.nomnom.recipe_service.kafka;

import com.nomnom.RecipeEvent;
import com.nomnom.RecipeViewedEvent;
import com.nomnom.NotificationEvent;
import com.nomnom.recipe_service.entity.OutboxEvent;
import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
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

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topics.recipe-added:recipe-added-topic}")
    private String recipeAddedTopic;

    @Value("${app.kafka.topics.recipe-removed:recipe-removed-topic}")
    private String recipeRemovedTopic;

    @Value("${app.kafka.topics.recipe-banned:recipe-banned-topic}")
    private String recipeBannedTopic;

    @Value("${app.kafka.topics.recipe-unbanned:recipe-unbanned-topic}")
    private String recipeUnbannedTopic;

    @Value("${app.kafka.topics.recipe-restored:recipe-restored-topic}")
    private String recipeRestoredTopic;

    @Value("${app.kafka.topics.recipe-liked:recipe-liked-topic}")
    private String recipeLikedTopic;

    @Value("${app.kafka.topics.recipe-viewed:recipe-viewed-topic}")
    private String recipeViewedTopic;

    @Value("${app.kafka.topics.recipe-search-changed:recipe-search-changed-topic}")
    private String recipeSearchChangedTopic;

    @EventListener(ApplicationReadyEvent.class)
    public void enqueueSearchBackfill() {
        repository.enqueueSearchBackfill(RecipeStatus.ALLOWED.ordinal(), RecipeStatus.BANNED.ordinal());
    }

    @Scheduled(fixedDelay = 1000)
    public void publishedEvent() {

        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();

        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case OutboxEvent.RECIPE_ADDED -> recipeAddedTopic;
                    case OutboxEvent.RECIPE_RESTORED -> recipeRestoredTopic;
                    case OutboxEvent.RECIPE_REMOVED -> recipeRemovedTopic;
                    case OutboxEvent.RECIPE_BANNED -> recipeBannedTopic;
                    case OutboxEvent.RECIPE_UNBANNED -> recipeUnbannedTopic;
                    case OutboxEvent.RECIPE_LIKED -> recipeLikedTopic;
                    case OutboxEvent.RECIPE_VIEWED -> recipeViewedTopic;
                    case OutboxEvent.RECIPE_SEARCH_CHANGED -> recipeSearchChangedTopic;
                    default -> throw new IllegalArgumentException(
                            "Unknown event type: " + event.getEventType());
                };

                Object payload = switch (event.getEventType()) {
                    case OutboxEvent.RECIPE_LIKED ->
                            objectMapper.readValue(event.getPayload(), NotificationEvent.class).withEventId(event.getId());
                    case OutboxEvent.RECIPE_VIEWED ->
                            event.getPayload() == null
                                    ? new RecipeViewedEvent(event.getAggregateId(), event.getViewerId(),
                                            event.getId(), event.getCreatedAt())
                                    : objectMapper.readValue(event.getPayload(), RecipeViewedEvent.class).withEventId(event.getId());
                    default -> new RecipeEvent(event.getAggregateId(), event.getId(), event.getCreatedAt());
                };
                kafkaTemplate.send(topic, event.getAggregateId().toString(), objectMapper.writeValueAsString(payload)).get();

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
