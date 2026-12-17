package com.nomnom.authorization_service.kafka;

import com.nomnom.UserModerationEvent;
import com.nomnom.UserRegisteredEvent;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import tools.jackson.databind.ObjectMapper;
import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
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
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topics.user-registered:user-registered-topic}")
    private String userRegisteredTopic;

    @Value("${app.kafka.topics.user-restored}")
    private String userRestoredTopic;

    @Value("${app.kafka.topics.recipe-restore-requested}")
    private String recipeRestoreRequestedTopic;

    @Value("${app.kafka.topics.user-moderation-changed}")
    private String userModerationChangedTopic;

    @EventListener(ApplicationReadyEvent.class)
    public void enqueueProfileBackfill() {
        repository.enqueueProfileBackfill();
    }

    @Scheduled(fixedDelay = 1000)
    public void publishEvent() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case OutboxEvent.USER_MODERATION_CHANGED -> userModerationChangedTopic;
                    case OutboxEvent.USER_RESTORED -> userRestoredTopic;
                    case OutboxEvent.RECIPE_RESTORE_REQUESTED -> recipeRestoreRequestedTopic;
                    case OutboxEvent.USER_REGISTERED, "USER_PROFILE_BACKFILLED",
                            "USER_USERNAME_BACKFILLED" -> userRegisteredTopic;
                    default -> throw new IllegalArgumentException(
                            "Unknown event type: " + event.getEventType()
                    );
                };

                String key = event.getAggregateId().toString();
                if (userRegisteredTopic.equals(topic)) {
                    // A released username can be claimed by a different account.
                    kafkaTemplate.send(topic, 0, key, getPayload(event)).get();
                } else {
                    kafkaTemplate.send(topic, key, getPayload(event)).get();
                }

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
                return;
            }
        }
    }

    private String getPayload(OutboxEvent event) {
        if (OutboxEvent.USER_REGISTERED.equals(event.getEventType()) || "USER_PROFILE_BACKFILLED".equals(event.getEventType())
                || "USER_USERNAME_BACKFILLED".equals(event.getEventType())) {
            UserRegisteredEvent profile = objectMapper.readValue(event.getPayload(), UserRegisteredEvent.class);
            return objectMapper.writeValueAsString(profile.withEventId(event.getId()));
        }
        if (!OutboxEvent.USER_MODERATION_CHANGED.equals(event.getEventType())) {
            return event.getPayload();
        }
        UserModerationEvent change = objectMapper.readValue(event.getPayload(), UserModerationEvent.class);
        return objectMapper.writeValueAsString(new UserModerationEvent(change.userId(), change.banned(), event.getId()));
    }
}
