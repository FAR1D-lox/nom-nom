package com.nomnom.authorization_service.service;

import com.nomnom.UserModerationEvent;
import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import tools.jackson.databind.ObjectMapper;
import com.nomnom.UserRole;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.exception.UserNotFoundException;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.service.impl.JwtServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserModerationService {

    private final AuthorizationRepository repository;
    private final JwtServiceImpl jwt;
    private final OutboxEventRepository outbox;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public UserRole currentRole(String authorization) {
        AuthorizationEntity account = repository.findById(jwt.requireUserId(authorization))
                .orElseThrow(() -> new UserNotFoundException("Account is unavailable"));
        return account.isBanned() ? UserRole.BANNED : account.getRole();
    }

    @Transactional
    public void setBanned(String authorization, Long targetId, boolean banned) {
        Long actorId = jwt.requireUserId(authorization);
        if (actorId.equals(targetId)) {
            throw new AccessDeniedException("You cannot moderate your own account");
        }

        AuthorizationEntity first = lock(Math.min(actorId, targetId));
        AuthorizationEntity second = lock(Math.max(actorId, targetId));
        AuthorizationEntity actor = first.getId().equals(actorId) ? first : second;
        AuthorizationEntity target = first.getId().equals(targetId) ? first : second;

        boolean canModerate = !actor.isBanned() && switch (actor.getRole()) {
            case ADMIN -> target.getRole() == UserRole.DEFAULT || target.getRole() == UserRole.MODERATOR;
            case MODERATOR -> target.getRole() == UserRole.DEFAULT;
            default -> false;
        };
        if (!canModerate) {
            throw new AccessDeniedException("You cannot moderate this account");
        }
        if (target.isBanned() != banned) {
            target.setBanned(banned);
            OutboxEvent event = new OutboxEvent();
            event.setAggregateId(targetId);
            event.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
            event.setEventType(OutboxEvent.USER_MODERATION_CHANGED);
            event.setPayload(objectMapper.writeValueAsString(new UserModerationEvent(targetId, banned, null)));
            outbox.save(event);
        }
    }

    private AuthorizationEntity lock(Long id) {
        return repository.findActiveForUpdate(id)
                .orElseThrow(() -> new UserNotFoundException("Account is unavailable"));
    }
}
