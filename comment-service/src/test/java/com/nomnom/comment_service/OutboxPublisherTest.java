package com.nomnom.comment_service;

import com.nomnom.comment_service.kafka.OutboxPublisher;

import com.nomnom.CommentAddedEvent;
import com.nomnom.CommentRemovedEvent;
import com.nomnom.NotificationEvent;
import com.nomnom.comment_service.entity.OutboxEvent;
import com.nomnom.comment_service.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    private static final String COMMENT_ADDED_TOPIC = "comment-added-topic";
    private static final String COMMENT_REMOVED_TOPIC = "comment-removed-topic";
    private static final String COMMENT_RESTORED_TOPIC = "comment-restored-topic";
    private static final Long RECIPE_ID = 10L;
    private static final Long ROOT_COMMENT_ID = 21L;
    private static final Long REPLY_COMMENT_ID = 22L;
    private static final Long ADD_OUTBOX_ID = 100L;
    private static final Long REMOVE_OUTBOX_ID = 101L;
    private static final Long RESTORE_OUTBOX_ID = 102L;

    @Mock
    private OutboxEventRepository repository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void publishesCommentIdsAndOutboxIdForEachLifecycleTopic() {
        List<Long> removedCommentIds = List.of(ROOT_COMMENT_ID, REPLY_COMMENT_ID);
        OutboxEvent added = outboxEvent(ADD_OUTBOX_ID, OutboxEvent.COMMENT_ADDED,
                new CommentAddedEvent(RECIPE_ID, ROOT_COMMENT_ID, null));
        OutboxEvent removed = outboxEvent(REMOVE_OUTBOX_ID, OutboxEvent.COMMENT_REMOVED,
                new CommentRemovedEvent(RECIPE_ID, removedCommentIds, null));
        OutboxEvent restored = outboxEvent(RESTORE_OUTBOX_ID, OutboxEvent.COMMENT_RESTORED,
                new CommentAddedEvent(RECIPE_ID, ROOT_COMMENT_ID, null));
        when(repository.findTop100ByPublishedAtIsNullOrderByIdAsc()).thenReturn(List.of(added, removed, restored));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        OutboxPublisher publisher = new OutboxPublisher(kafkaTemplate, repository, objectMapper);
        ReflectionTestUtils.setField(publisher, "commentAddedTopic", COMMENT_ADDED_TOPIC);
        ReflectionTestUtils.setField(publisher, "commentRemovedTopic", COMMENT_REMOVED_TOPIC);
        ReflectionTestUtils.setField(publisher, "commentRestoredTopic", COMMENT_RESTORED_TOPIC);
        publisher.publishedEvent();

        ArgumentCaptor<String> additions = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> removals = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> restorations = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq(COMMENT_ADDED_TOPIC), eq(RECIPE_ID.toString()), additions.capture());
        verify(kafkaTemplate).send(eq(COMMENT_REMOVED_TOPIC), eq(RECIPE_ID.toString()), removals.capture());
        verify(kafkaTemplate).send(eq(COMMENT_RESTORED_TOPIC), eq(RECIPE_ID.toString()), restorations.capture());
        assertEquals(new CommentAddedEvent(RECIPE_ID, ROOT_COMMENT_ID, ADD_OUTBOX_ID),
                objectMapper.readValue(additions.getValue(), CommentAddedEvent.class));
        assertEquals(new CommentRemovedEvent(RECIPE_ID, removedCommentIds, REMOVE_OUTBOX_ID),
                objectMapper.readValue(removals.getValue(), CommentRemovedEvent.class));
        assertEquals(new CommentAddedEvent(RECIPE_ID, ROOT_COMMENT_ID, RESTORE_OUTBOX_ID),
                objectMapper.readValue(restorations.getValue(), CommentAddedEvent.class));
        verify(repository).save(added);
        verify(repository).save(removed);
        verify(repository).save(restored);
    }

    @ParameterizedTest
    @CsvSource({
            "COMMENT_ANSWERED, commentAnsweredTopic, comment-answered-topic",
            "COMMENT_LIKED, commentLikedTopic, comment-liked-topic"
    })
    void publishesNotificationsWithTheOutboxId(String eventType, String topicField, String topic) {
        NotificationEvent notification = new NotificationEvent(3L, REPLY_COMMENT_ID, "Update");
        OutboxEvent event = outboxEvent(ADD_OUTBOX_ID, eventType, notification);
        when(repository.findTop100ByPublishedAtIsNullOrderByIdAsc()).thenReturn(List.of(event));
        when(kafkaTemplate.send(eq(topic), eq(RECIPE_ID.toString()), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));
        OutboxPublisher publisher = new OutboxPublisher(kafkaTemplate, repository, objectMapper);
        ReflectionTestUtils.setField(publisher, topicField, topic);

        publisher.publishedEvent();

        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq(topic), eq(RECIPE_ID.toString()), message.capture());
        assertEquals(notification.withEventId(ADD_OUTBOX_ID), objectMapper.readValue(message.getValue(), NotificationEvent.class));
        verify(repository).save(event);
    }

    private OutboxEvent outboxEvent(Long id, String eventType, Object payload) {
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setAggregateId(RECIPE_ID);
        event.setEventType(eventType);
        event.setPayload(objectMapper.writeValueAsString(payload));
        return event;
    }
}
