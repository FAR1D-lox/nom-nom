package com.nomnom;

public record UserRegisteredEvent(Long id, String username, UserRole role, String mail, Long eventId) {

    public UserRegisteredEvent(Long id, String username, UserRole role) {
        this(id, username, role, null, null);
    }

    public UserRegisteredEvent withEventId(Long id) {
        return new UserRegisteredEvent(this.id, username, role, mail, id);
    }
}
