package com.nomnom.notification_service.kafka;

import com.nomnom.NotificationEvent;
import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.exception.InvalidNotificationException;
import com.nomnom.notification_service.mapper.RequestAddNotificationDto;
import com.nomnom.notification_service.repository.NotificationRepository;
import com.nomnom.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
@Transactional
public class NotificationKafkaListener {

    private final ObjectMapper objectMapper;
    private final NotificationRepository repository;
    private final NotificationService service;

    @KafkaListener(topics = "${app.kafka.topics.user-subscribed:user-subscribed-topic}", groupId = "notification-service")
    public void userSubscribed(String payload) {
        addNotification(payload, NotificationType.FOLLOW);
    }

    @KafkaListener(topics = "${app.kafka.topics.comment-answered:comment-answered-topic}", groupId = "notification-service")
    public void commentAnswered(String payload) {
        addNotification(payload, NotificationType.COMMENT_ANSWER);
    }

    @KafkaListener(topics = "${app.kafka.topics.recipe-liked:recipe-liked-topic}", groupId = "notification-service")
    public void recipeLiked(String payload) {
        addNotification(payload, NotificationType.RECIPE_LIKE);
    }

    @KafkaListener(topics = "${app.kafka.topics.comment-liked:comment-liked-topic}", groupId = "notification-service")
    public void commentLiked(String payload) {
        addNotification(payload, NotificationType.COMMENT_LIKE);
    }

    private void addNotification(String payload, NotificationType type) {
        NotificationEvent event = objectMapper.readValue(payload, NotificationEvent.class);
        if (event == null || event.eventId() == null) {
            throw new InvalidNotificationException("Notification event ID is required");
        }
        if (repository.recordReceipt(type.name() + ":" + event.eventId()) != 0) {
            service.addNotification(new RequestAddNotificationDto(event.userId(), event.notifiedId(), event.message()), type);
        }
    }
}
