package com.nomnom.user_service.kafka;

import com.nomnom.UserRemovedEvent;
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
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private static final long OUTBOX_POLL_INTERVAL_MS = 1_000;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topics.user-removed}")
    private String userRemovedTopic;

    @Scheduled(fixedDelay = OUTBOX_POLL_INTERVAL_MS)
    public void publishEvents() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                UserRemovedEvent userRemoved = new UserRemovedEvent(event.getAggregateId());
                String payload = objectMapper.writeValueAsString(userRemoved);
                kafkaTemplate.send(
                        userRemovedTopic,
                        event.getAggregateId().toString(),
                        payload).get();

                event.setPublishedAt(Instant.now());
                repository.save(event);

            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception exception) {
                log.error("Failed to publish user removal event with id = {}", event.getId(), exception);
            }
        }
    }
}
