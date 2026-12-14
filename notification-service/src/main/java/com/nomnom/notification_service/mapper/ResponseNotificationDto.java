package com.nomnom.notification_service.mapper;

import com.nomnom.notification_service.enums.NotificationType;

import java.time.Instant;

public record ResponseNotificationDto(
        Long id,
        String message,
        boolean isRead,
        NotificationType type,
        Long notifiedId,
        Instant notifiedAt) {
}
