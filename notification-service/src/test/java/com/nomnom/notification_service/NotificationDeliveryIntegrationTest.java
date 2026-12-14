package com.nomnom.notification_service;

import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.exception.InvalidNotificationException;
import com.nomnom.notification_service.kafka.NotificationKafkaListener;
import com.nomnom.notification_service.mapper.ResponseNotificationDto;
import com.nomnom.notification_service.service.impl.NotificationServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@Transactional
class NotificationDeliveryIntegrationTest {

    @Autowired
    private NotificationKafkaListener listener;

    @Autowired
    private NotificationServiceImpl service;

    @Autowired
    private EntityManager entityManager;

    @Test
    void mapsEachTopicDeduplicatesDeliveryAndPurgesExpiredNotifications() {
        String payload = """
                {"userId":3,"notifiedId":12,"message":"Update","eventId":67}
                """;
        listener.userSubscribed(payload);
        listener.commentAnswered(payload);
        listener.recipeLiked(payload);
        listener.commentLiked(payload);
        listener.commentLiked(payload);

        List<ResponseNotificationDto> firstPage = service.getNotifications(3L, null, 2);
        assertEquals(List.of(NotificationType.COMMENT_LIKE, NotificationType.RECIPE_LIKE), types(firstPage));
        List<ResponseNotificationDto> secondPage = service.getNotifications(3L, firstPage.getLast().id(), 2);
        assertEquals(List.of(NotificationType.COMMENT_ANSWER, NotificationType.FOLLOW), types(secondPage));
        assertEquals(List.of(), service.getNotifications(3L, secondPage.getLast().id(), 2));
        assertEquals(List.of(), service.getNotifications(4L, null, 40));

        entityManager.createQuery("""
                update NotificationEntity n set n.notifiedAt = :expired
                where n.userId = :userId and n.type = :type
                """)
                .setParameter("expired", Instant.now().minus(15, ChronoUnit.DAYS))
                .setParameter("userId", 3L)
                .setParameter("type", NotificationType.COMMENT_LIKE)
                .executeUpdate();
        entityManager.clear();
        assertEquals(List.of(NotificationType.RECIPE_LIKE, NotificationType.COMMENT_ANSWER, NotificationType.FOLLOW),
                types(service.getNotifications(3L, null, 40)));

        service.purgeExpired();
        listener.commentLiked(payload);
        assertEquals(3L, entityManager.createQuery(
                        "select count(n) from NotificationEntity n where n.userId = :userId", Long.class)
                .setParameter("userId", 3L)
                .getSingleResult());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void rollsBackTheReceiptWhenSavingTheNotificationFails() {
        String invalidPayload = """
                {"userId":3,"notifiedId":12,"message":"","eventId":68}
                """;

        assertThrows(InvalidNotificationException.class, () -> listener.commentLiked(invalidPayload));

        assertEquals(0L, entityManager.createQuery(
                        "select count(r) from NotificationReceipt r where r.id = :id", Long.class)
                .setParameter("id", "COMMENT_LIKE:68")
                .getSingleResult());
    }

    private List<NotificationType> types(List<ResponseNotificationDto> notifications) {
        return notifications.stream().map(ResponseNotificationDto::type).toList();
    }
}
