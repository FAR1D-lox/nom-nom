package com.nomnom;

public record UserSearchChangedEvent(Long userId, String username, Long eventId, boolean banned) {

    public UserSearchChangedEvent(Long userId, String username, Long eventId) {
        this(userId, username, eventId, false);
    }
}
