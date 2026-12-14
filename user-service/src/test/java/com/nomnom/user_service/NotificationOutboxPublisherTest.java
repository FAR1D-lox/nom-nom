package com.nomnom.user_service;

import com.nomnom.user_service.kafka.OutboxPublisher;

import com.nomnom.NotificationEvent;
import com.nomnom.user_service.entity.OutboxEvent;
import com.nomnom.user_service.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationOutboxPublisherTest {

    private static final String TOPIC = "user-subscribed-topic";

    @Mock
    private OutboxEventRepository repository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void retriesAnUnacknowledgedNotificationWithTheSameEventId() {
        NotificationEvent notification = new NotificationEvent(3L, 3L, "Milestone reached");
        OutboxEvent event = new OutboxEvent();
        event.setId(67L);
        event.setAggregateId(3L);
        event.setEventType(OutboxEvent.USER_SUBSCRIBED);
        event.setPayload(objectMapper.writeValueAsString(notification));
        when(repository.findTop100ByPublishedAtIsNullOrderByIdAsc()).thenReturn(List.of(event));
        when(kafkaTemplate.send(eq(TOPIC), eq("3"), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Broker unavailable")))
                .thenReturn(CompletableFuture.completedFuture(null));
        OutboxPublisher publisher = new OutboxPublisher(repository, kafkaTemplate, objectMapper);
        ReflectionTestUtils.setField(publisher, "userSubscribedTopic", TOPIC);

        publisher.publishEvents();

        assertNull(event.getPublishedAt());
        verify(repository).findTop100ByPublishedAtIsNullOrderByIdAsc();
        verifyNoMoreInteractions(repository);

        publisher.publishEvents();

        ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate, times(2)).send(eq(TOPIC), eq("3"), sent.capture());
        assertEquals(List.of(notification.withEventId(67L), notification.withEventId(67L)),
                sent.getAllValues().stream().map(payload -> objectMapper.readValue(payload, NotificationEvent.class)).toList());
        assertNotNull(event.getPublishedAt());
        verify(repository).save(event);
    }
}
