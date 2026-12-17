package com.nomnom.user_service.kafka;

import com.nomnom.UserRemovedEvent;
import com.nomnom.NotificationEvent;
import com.nomnom.UserSearchChangedEvent;
import com.nomnom.user_service.entity.OutboxEvent;
import com.nomnom.user_service.repository.OutboxEventRepository;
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

@Component
@Slf4j
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topics.user-removed}")
    private String userRemovedTopic;

    @Value("${app.kafka.topics.user-subscribed:user-subscribed-topic}")
    private String userSubscribedTopic;

    @Value("${app.kafka.topics.user-search-changed:user-search-changed-topic}")
    private String userSearchChangedTopic;

    @EventListener(ApplicationReadyEvent.class)
    public void enqueueSearchBackfill() {
        repository.enqueueSearchBackfill();
    }

    @Scheduled(fixedDelay = 1000)
    public void publishEvents() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case OutboxEvent.USER_SUBSCRIBED -> userSubscribedTopic;
                    case OutboxEvent.USER_SEARCH_CHANGED -> userSearchChangedTopic;
                    case OutboxEvent.USER_REMOVED -> userRemovedTopic;
                    default -> throw new IllegalArgumentException("Unknown event type: " + event.getEventType());
                };
                Object eventPayload = switch (event.getEventType()) {
                    case OutboxEvent.USER_SUBSCRIBED ->
                            objectMapper.readValue(event.getPayload(), NotificationEvent.class).withEventId(event.getId());
                    case OutboxEvent.USER_SEARCH_CHANGED ->
                            new UserSearchChangedEvent(event.getAggregateId(), event.getSearchUsername(), event.getId(), Boolean.TRUE.equals(event.getSearchBanned()));
                    default -> new UserRemovedEvent(event.getAggregateId(), event.getId(), event.getCreatedAt());
                };
                kafkaTemplate.send(topic, event.getAggregateId().toString(),
                        objectMapper.writeValueAsString(eventPayload)).get();

                event.setPublishedAt(Instant.now());
                repository.save(event);

            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception exception) {
                log.error("Failed to publish user outbox event with id = {}", event.getId(), exception);
            }
        }
    }
}
