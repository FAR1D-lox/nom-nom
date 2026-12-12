package com.nomnom;

import java.time.Instant;

public record UserRemovedEvent(Long userId, Long deletionId, Instant occurredAt) {

    public UserRemovedEvent(Long userId, Long deletionId) {
        this(userId, deletionId, null);
    }
}
