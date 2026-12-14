package com.nomnom.comment_service.kafka;

import com.nomnom.CommentAddedEvent;
import com.nomnom.NotificationEvent;
import com.nomnom.CommentRemovedEvent;
import com.nomnom.comment_service.entity.OutboxEvent;
import com.nomnom.comment_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;

@Component
@Slf4j
@RequiredArgsConstructor
public class OutboxPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topics.comment-added}")
    private String commentAddedTopic;

    @Value("${app.kafka.topics.comment-removed}")
    private String commentRemovedTopic;

    @Value("${app.kafka.topics.comment-restored}")
    private String commentRestoredTopic;

    @Value("${app.kafka.topics.comment-answered:comment-answered-topic}")
    private String commentAnsweredTopic;

    @Value("${app.kafka.topics.comment-liked:comment-liked-topic}")
    private String commentLikedTopic;

    @Scheduled(fixedDelay = 1000)
    public void publishedEvent() {
        List<OutboxEvent> events = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();

        for (OutboxEvent event : events) {
            try {
                publish(event);

                event.setPublishedAt(Instant.now());
                repository.save(event);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Outbox publishing interrupted", e);
                return;
            } catch (Exception e) {
                log.error("Failed to publish outbox with id = {}", event.getId(), e);
            }
        }
    }

    private void publish(OutboxEvent event) throws InterruptedException, ExecutionException {
        String topic;
        String payload;

        switch (event.getEventType()) {
            case OutboxEvent.COMMENT_ADDED, OutboxEvent.COMMENT_RESTORED -> {
                CommentAddedEvent comment = objectMapper.readValue(event.getPayload(), CommentAddedEvent.class);
                topic = OutboxEvent.COMMENT_RESTORED.equals(event.getEventType()) ? commentRestoredTopic : commentAddedTopic;
                payload = objectMapper.writeValueAsString(
                        new CommentAddedEvent(comment.recipeId(), comment.commentId(), event.getId()));
            }
            case OutboxEvent.COMMENT_REMOVED -> {
                CommentRemovedEvent comment = objectMapper.readValue(event.getPayload(), CommentRemovedEvent.class);
                topic = commentRemovedTopic;
                payload = objectMapper.writeValueAsString(
                        new CommentRemovedEvent(comment.recipeId(), comment.commentIds(), event.getId()));
            }
            case OutboxEvent.COMMENT_ANSWERED, OutboxEvent.COMMENT_LIKED -> {
                topic = OutboxEvent.COMMENT_ANSWERED.equals(event.getEventType()) ? commentAnsweredTopic : commentLikedTopic;
                NotificationEvent notification = objectMapper.readValue(event.getPayload(), NotificationEvent.class);
                payload = objectMapper.writeValueAsString(notification.withEventId(event.getId()));
            }
            default -> throw new IllegalArgumentException("Unknown event type: " + event.getEventType());
        }

        kafkaTemplate.send(topic, event.getAggregateId().toString(), payload).get();
    }
}
