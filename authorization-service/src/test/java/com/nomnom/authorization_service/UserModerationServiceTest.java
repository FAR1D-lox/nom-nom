package com.nomnom.authorization_service;

import com.nomnom.UserRole;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import com.nomnom.authorization_service.service.UserModerationService;
import com.nomnom.authorization_service.service.impl.JwtServiceImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserModerationServiceTest {

    private static final long ACTOR_ID = 1L;
    private static final long TARGET_ID = 2L;
    private static final String TOKEN = "Bearer test";

    private final AuthorizationRepository repository = mock(AuthorizationRepository.class);
    private final JwtServiceImpl jwt = mock(JwtServiceImpl.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final UserModerationService service =
            new UserModerationService(repository, jwt, outbox, JsonMapper.builder().build());

    @ParameterizedTest
    @CsvSource({"DEFAULT,ADMIN,false", "MODERATOR,DEFAULT,true", "MODERATOR,MODERATOR,false",
            "MODERATOR,ADMIN,false", "ADMIN,DEFAULT,true", "ADMIN,MODERATOR,true", "ADMIN,ADMIN,false"})
    void enforcesModerationHierarchy(UserRole actorRole, UserRole targetRole, boolean permitted) {
        AuthorizationEntity target = prepare(actorRole, targetRole);
        if (permitted) {
            service.setBanned(TOKEN, TARGET_ID, true);
            assertTrue(target.isBanned());
            verify(outbox).save(any());
        } else {
            assertThrows(AccessDeniedException.class, () -> service.setBanned(TOKEN, TARGET_ID, true));
            assertFalse(target.isBanned());
            verifyNoInteractions(outbox);
        }
    }

    @Test
    void unbanningAModeratorPreservesTheirRole() {
        AuthorizationEntity target = prepare(UserRole.ADMIN, UserRole.MODERATOR);
        target.setBanned(true);
        service.setBanned(TOKEN, TARGET_ID, false);
        assertFalse(target.isBanned());
        assertEquals(UserRole.MODERATOR, target.getRole());
    }

    private AuthorizationEntity prepare(UserRole actorRole, UserRole targetRole) {
        AuthorizationEntity actor = AuthorizationEntity.builder().id(ACTOR_ID).role(actorRole).build();
        AuthorizationEntity target = AuthorizationEntity.builder().id(TARGET_ID).role(targetRole).build();
        when(jwt.requireUserId(TOKEN)).thenReturn(ACTOR_ID);
        when(repository.findActiveForUpdate(ACTOR_ID)).thenReturn(Optional.of(actor));
        when(repository.findActiveForUpdate(TARGET_ID)).thenReturn(Optional.of(target));
        return target;
    }
}
