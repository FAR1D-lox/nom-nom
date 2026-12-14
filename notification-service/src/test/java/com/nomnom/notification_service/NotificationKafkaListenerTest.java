package com.nomnom.notification_service;

import com.nomnom.notification_service.kafka.NotificationKafkaListener;

import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.exception.InvalidNotificationException;
import com.nomnom.notification_service.mapper.RequestAddNotificationDto;
import com.nomnom.notification_service.repository.NotificationRepository;
import com.nomnom.notification_service.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.util.function.BiConsumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationKafkaListenerTest {

    private static final String PAYLOAD = """
            {"userId":3,"notifiedId":12,"message":"Update","eventId":67}
            """;

    @Mock
    private NotificationRepository repository;

    @Mock
    private NotificationService service;

    private NotificationKafkaListener listener;

    @BeforeEach
    void setUp() {
        listener = new NotificationKafkaListener(JsonMapper.builder().build(), repository, service);
    }

    @ParameterizedTest
    @MethodSource("deliveries")
    void mapsEveryListenerToItsNotificationType(Delivery delivery) {
        when(repository.recordReceipt(delivery.type().name() + ":67")).thenReturn(1);

        delivery.accept().accept(listener, PAYLOAD);

        verify(service).addNotification(new RequestAddNotificationDto(3L, 12L, "Update"), delivery.type());
    }

    @Test
    void ignoresAPreviouslyProcessedEvent() {
        listener.commentLiked(PAYLOAD);

        verify(repository).recordReceipt("COMMENT_LIKE:67");
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{}"})
    void rejectsEventsWithoutAnIdBeforeRecordingAReceipt(String payload) {
        assertThrows(InvalidNotificationException.class, () -> listener.commentLiked(payload));
        verifyNoInteractions(repository, service);
    }

    private static Stream<Delivery> deliveries() {
        return Stream.of(
                new Delivery(NotificationType.FOLLOW, NotificationKafkaListener::userSubscribed),
                new Delivery(NotificationType.COMMENT_ANSWER, NotificationKafkaListener::commentAnswered),
                new Delivery(NotificationType.RECIPE_LIKE, NotificationKafkaListener::recipeLiked),
                new Delivery(NotificationType.COMMENT_LIKE, NotificationKafkaListener::commentLiked)
        );
    }

    private record Delivery(NotificationType type, BiConsumer<NotificationKafkaListener, String> accept) {
    }
}
