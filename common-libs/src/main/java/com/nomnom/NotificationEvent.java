package com.nomnom;

public record NotificationEvent(Long userId, Long notifiedId, String message, Long eventId) {

    public NotificationEvent(Long userId, Long notifiedId, String message) {
        this(userId, notifiedId, message, null);
    }

    public NotificationEvent withEventId(Long id) {
        return new NotificationEvent(userId, notifiedId, message, id);
    }
}
