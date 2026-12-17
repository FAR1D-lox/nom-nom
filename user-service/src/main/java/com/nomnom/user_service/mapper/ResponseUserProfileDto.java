package com.nomnom.user_service.mapper;

import com.nomnom.UserRole;
import com.nomnom.user_service.SubscribeVision;

import java.time.Instant;

public record ResponseUserProfileDto(
        Long id,
        String username,
        UserRole role,
        Instant createdAt,
        Long subscribersCount,
        Long subscriptionsCount,
        SubscribeVision subscribeVision,
        String mail
) {

    public ResponseUserProfileDto(Long id, String username, UserRole role, Instant createdAt,
                                  Long subscribersCount, Long subscriptionsCount, SubscribeVision subscribeVision) {
        this(id, username, role, createdAt, subscribersCount, subscriptionsCount, subscribeVision, null);
    }
}
