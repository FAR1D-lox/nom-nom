package com.nomnom.ingredient_service.kafka;

import com.nomnom.ingredient_service.entity.OutboxEvent;
import com.nomnom.ingredient_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    private static final String INGREDIENT_DELETED_TOPIC = "ingredient-deleted-topic";

    @Scheduled(fixedDelay = 1000)
    public void publishEvent() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                String topic = switch (event.getEventType()) {
                    case "INGREDIENT_DELETED" -> INGREDIENT_DELETED_TOPIC;
                    default -> throw new IllegalArgumentException(
                            "Unknown event type: " + event.getEventType()
                    );
                };

                kafkaTemplate.send(topic,
                    event.getAggregateId().toString(),
                    event.getPayload()
                ).get();

                event.setPublishedAt(LocalDateTime.now());
                repository.save(event);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Outbox publishing interrupted", e);
                return;
            } catch (Exception e) {
                log.error(
                        "Failed to publish outbox event with id = {}",
                        event.getId(),
                        e
                );
            }
        }
    }


}
