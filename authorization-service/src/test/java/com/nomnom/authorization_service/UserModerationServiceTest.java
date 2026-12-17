package com.nomnom.authorization_service;

import com.nomnom.UserRole;
import com.nomnom.authorization_service.dto.RegisterRequest;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import com.nomnom.authorization_service.repository.RecoveryChallengeRepository;
import com.nomnom.authorization_service.service.UserModerationService;
import com.nomnom.authorization_service.service.impl.JwtServiceImpl;
import com.nomnom.authorization_service.service.impl.AuthorizationServiceImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserModerationServiceTest {

    private static final long ACTOR_ID = 1L;
    private static final long TARGET_ID = 2L;

    private final AuthorizationRepository repository = mock(AuthorizationRepository.class);
    private final JwtServiceImpl jwt = mock(JwtServiceImpl.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final UserModerationService service =
            new UserModerationService(repository, outbox, JsonMapper.builder().build());

    @ParameterizedTest
    @CsvSource({"DEFAULT,ADMIN,false", "MODERATOR,DEFAULT,true", "MODERATOR,MODERATOR,false",
            "MODERATOR,ADMIN,false", "ADMIN,DEFAULT,true", "ADMIN,MODERATOR,true", "ADMIN,ADMIN,false"})
    void enforcesModerationHierarchy(UserRole actorRole, UserRole targetRole, boolean permitted) {
        AuthorizationEntity target = prepare(actorRole, targetRole);
        if (permitted) {
            service.setBanned(ACTOR_ID, TARGET_ID, true);
            assertTrue(target.isBanned());
            verify(outbox).save(any());
        } else {
            assertThrows(AccessDeniedException.class, () -> service.setBanned(ACTOR_ID, TARGET_ID, true));
            assertFalse(target.isBanned());
            verifyNoInteractions(outbox);
        }
    }

    @Test
    void unbanningAModeratorPreservesTheirRole() {
        AuthorizationEntity target = prepare(UserRole.ADMIN, UserRole.MODERATOR);
        target.setBanned(true);
        service.setBanned(ACTOR_ID, TARGET_ID, false);
        assertFalse(target.isBanned());
        assertEquals(UserRole.MODERATOR, target.getRole());
    }

    @Test
    void publicRegistrationAlwaysCreatesAnOrdinaryUser() {
        var accounts = accountsService();
        captureCreatedAccount();
        accounts.register(new RegisterRequest("reader", "reader@example.org", "password", UserRole.ADMIN));

        assertEquals(UserRole.DEFAULT, savedRole());
    }

    @Test
    void administratorCanCreateModeratorButCannotIssueAnotherAdminRole() {
        prepare(UserRole.ADMIN, UserRole.DEFAULT);
        var accounts = accountsService();
        captureCreatedAccount();
        assertEquals(TARGET_ID, accounts.createModerator(ACTOR_ID,
                new RegisterRequest("moderator", "moderator@example.org", "password", UserRole.ADMIN)));

        assertEquals(UserRole.MODERATOR, savedRole());
    }

    @Test
    void moderatorCannotCreateAnotherModerator() {
        prepare(UserRole.MODERATOR, UserRole.DEFAULT);
        var accounts = accountsService();
        assertThrows(AccessDeniedException.class, () -> accounts.createModerator(ACTOR_ID,
                new RegisterRequest("moderator", "moderator@example.org", "password", UserRole.MODERATOR)));

        verify(repository, never()).save(any());
    }

    @Test
    void adminBootstrapCanOnlyClaimAnEmptyDatabaseOnce() {
        var accounts = accountsService();
        captureCreatedAccount();
        when(repository.claimAccountSetup()).thenReturn(1, 0);
        RegisterRequest request = new RegisterRequest("admin", "admin@example.org", "password", null);

        accounts.bootstrapAdmin(request);
        accounts.bootstrapAdmin(request);

        assertEquals(UserRole.ADMIN, savedRole());
    }

    private AuthorizationServiceImpl accountsService() {
        return new AuthorizationServiceImpl(repository, jwt, mock(PasswordEncoder.class),
                JsonMapper.builder().build(), outbox, mock(RecoveryChallengeRepository.class));
    }

    private void captureCreatedAccount() {
        when(repository.save(any(AuthorizationEntity.class))).thenAnswer(invocation -> {
            AuthorizationEntity account = invocation.getArgument(0);
            account.setId(TARGET_ID);
            return account;
        });
    }

    private UserRole savedRole() {
        ArgumentCaptor<AuthorizationEntity> account = ArgumentCaptor.forClass(AuthorizationEntity.class);
        verify(repository).save(account.capture());
        return account.getValue().getRole();
    }

    private AuthorizationEntity prepare(UserRole actorRole, UserRole targetRole) {
        AuthorizationEntity actor = AuthorizationEntity.builder().id(ACTOR_ID).role(actorRole).build();
        AuthorizationEntity target = AuthorizationEntity.builder().id(TARGET_ID).role(targetRole).build();
        when(repository.findActiveForUpdate(ACTOR_ID)).thenReturn(Optional.of(actor));
        when(repository.findActiveForUpdate(TARGET_ID)).thenReturn(Optional.of(target));
        return target;
    }
}
