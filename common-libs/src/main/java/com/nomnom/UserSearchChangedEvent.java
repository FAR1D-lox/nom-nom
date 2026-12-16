package com.nomnom;

public record UserSearchChangedEvent(Long userId, String username, Long eventId) {
}
