package com.nomnom;

public record UserModerationEvent(Long userId, boolean banned, Long eventId) {
}
