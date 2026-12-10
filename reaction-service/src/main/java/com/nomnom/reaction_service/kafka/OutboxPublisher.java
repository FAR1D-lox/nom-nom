package com.nomnom.reaction_service.kafka;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.reaction_service.entity.OutboxEvent;
import com.nomnom.reaction_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private static final long OUTBOX_POLL_INTERVAL_MS = 1_000;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    private static final String RECIPE_REACTION_ADDED_TOPIC = "recipe-reaction-added-topic";
    private static final String RECIPE_REACTION_REMOVED_TOPIC = "recipe-reaction-removed-topic";
    private static final String COMMENT_REACTION_ADDED_TOPIC = "comment-reaction-added-topic";
    private static final String COMMENT_REACTION_REMOVED_TOPIC = "comment-reaction-removed-topic";

    @Scheduled(fixedDelay = OUTBOX_POLL_INTERVAL_MS)
    public void publishedEvent() {

        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();

        if (events.isEmpty())
            return;

        List<CompletableFuture<Boolean>> futures = events.stream().map(
                event -> {
                    try {
                        String topic = resolveTopic(event.getEventType());
                        ReactionChangedEvent reaction = new ReactionChangedEvent(event.getAggregateId(), event.getPayload());
                        String payload = objectMapper.writeValueAsString(reaction);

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
            case OutboxEvent.RECIPE_REACTION_REMOVED -> RECIPE_REACTION_REMOVED_TOPIC;
            case OutboxEvent.RECIPE_REACTION_ADDED -> RECIPE_REACTION_ADDED_TOPIC;
            case OutboxEvent.COMMENT_REACTION_REMOVED -> COMMENT_REACTION_REMOVED_TOPIC;
            case OutboxEvent.COMMENT_REACTION_ADDED -> COMMENT_REACTION_ADDED_TOPIC;
            default -> throw new IllegalArgumentException("Unknown event type: " + eventType);
        };
    }
}
