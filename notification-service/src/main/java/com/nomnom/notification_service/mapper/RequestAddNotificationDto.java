package com.nomnom.notification_service.mapper;

public record RequestAddNotificationDto(
        Long userId,
        Long notifiedId,
        String message) {
}
