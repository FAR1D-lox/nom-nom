package com.nomnom.reaction_service.kafka;

import com.nomnom.ReactionChangedEvent;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.ObjectMapper;
import com.nomnom.reaction_service.entity.OutboxEvent;
import com.nomnom.reaction_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Component
@Slf4j
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topics.recipe-reaction-added}")
    private String recipeReactionAddedTopic;

    @Value("${app.kafka.topics.recipe-reaction-removed}")
    private String recipeReactionRemovedTopic;

    @Value("${app.kafka.topics.comment-reaction-added}")
    private String commentReactionAddedTopic;

    @Value("${app.kafka.topics.comment-reaction-removed}")
    private String commentReactionRemovedTopic;

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    public void publishedEvent() {

        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();

        if (events.isEmpty())
            return;

        List<CompletableFuture<Boolean>> futures = events.stream().map(
                event -> {
                    try {
                        String topic = resolveTopic(event.getEventType());
                        ReactionChangedEvent change = objectMapper.readValue(event.getPayload(), ReactionChangedEvent.class);
                        String payload = objectMapper.writeValueAsString(new ReactionChangedEvent(
                                change.targetId(), change.userId(), change.previousReaction(), change.reaction(), event.getId()));

                        return kafkaTemplate.send(
                                topic,
                                event.getAggregateId().toString(),
                                payload
                        ).handle((result, exception) -> {
                            if (exception != null) {
                                log.error(
                                        "Failed to publish outbox event with id = {}",
                                        event.getId(),
                                        exception
                                );
                                return false;
                            }
                            return true;
                        });
                    } catch (Exception e) {
                        log.error("Failed to publish outbox with id = {}", event.getId(), e);
                        return CompletableFuture.completedFuture(false);
                        }
                }
        ).toList();

        CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0])
        ).join();

        Instant now = Instant.now();
        for (int i = 0; i < events.size(); i++) {
            if (futures.get(i).join()) {
                events.get(i).setPublishedAt(now);
            }
        }

        repository.saveAll(events);
    }

    private String resolveTopic(String eventType) {
        return switch (eventType) {
            case OutboxEvent.RECIPE_REACTION_REMOVED -> recipeReactionRemovedTopic;
            case OutboxEvent.RECIPE_REACTION_ADDED -> recipeReactionAddedTopic;
            case OutboxEvent.COMMENT_REACTION_REMOVED -> commentReactionRemovedTopic;
            case OutboxEvent.COMMENT_REACTION_ADDED -> commentReactionAddedTopic;
            default -> throw new IllegalArgumentException("Unknown event type: " + eventType);
        };
    }
}
