package com.nomnom.user_service.kafka;

import com.nomnom.UserRemovedEvent;
import com.nomnom.NotificationEvent;
import com.nomnom.user_service.entity.OutboxEvent;
import com.nomnom.user_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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

    @Scheduled(fixedDelay = 1000)
    public void publishEvents() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                boolean subscribed = OutboxEvent.USER_SUBSCRIBED.equals(event.getEventType());
                String payload = subscribed
                        ? objectMapper.writeValueAsString(
                                objectMapper.readValue(event.getPayload(), NotificationEvent.class).withEventId(event.getId()))
                        : objectMapper.writeValueAsString(
                                new UserRemovedEvent(event.getAggregateId(), event.getId(), event.getCreatedAt()));
                kafkaTemplate.send(
                        subscribed ? userSubscribedTopic : userRemovedTopic,
                        event.getAggregateId().toString(),
                        payload).get();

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
