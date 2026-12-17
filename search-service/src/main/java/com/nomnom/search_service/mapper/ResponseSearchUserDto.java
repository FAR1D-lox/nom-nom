package com.nomnom.search_service.mapper;

import com.fasterxml.jackson.annotation.JsonInclude;

public record ResponseSearchUserDto(
        Long userId,
        String username,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean banned
) {
    public ResponseSearchUserDto(Long userId, String username) {
        this(userId, username, null);
    }
}
