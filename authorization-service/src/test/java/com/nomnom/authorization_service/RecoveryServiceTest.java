package com.nomnom.authorization_service;

import com.nomnom.UserRole;
import com.nomnom.authorization_service.dto.RecoveryConfirmation;
import com.nomnom.authorization_service.dto.RecoveryRequest;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.entity.RecoveryChallenge;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import com.nomnom.authorization_service.repository.RecoveryChallengeRepository;
import com.nomnom.authorization_service.service.LifecycleEventService;
import com.nomnom.authorization_service.service.RecoveryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RecoveryServiceTest {

    private static final long OWNER_ID = 4L;
    private static final long RECIPE_ID = 8L;
    private static final String MAIL = "owner@example.test";

    private final AuthorizationRepository accounts = mock(AuthorizationRepository.class);
    private final RecoveryChallengeRepository challenges = mock(RecoveryChallengeRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final LifecycleEventService lifecycle = mock(LifecycleEventService.class);
    private final RecoveryService service = new RecoveryService(
            accounts, challenges, outbox, new BCryptPasswordEncoder(4), JsonMapper.builder().build(), lifecycle);

    @Test
    void issuesAScopedHashedCodeAndConsumesItAfterOneSuccessfulConfirmation() {
        AuthorizationEntity account = account();
        when(accounts.findForRecovery(MAIL)).thenReturn(Optional.of(account));

        RecoveryService.RecoveryMail mail = service.requestCode(new RecoveryRequest(MAIL, RECIPE_ID), OWNER_ID).orElseThrow();
        assertEquals(6, mail.code().length());
        assertTrue(mail.code().chars().allMatch(character -> character >= '0' && character <= '9'));
        assertEquals(MAIL, mail.address());

        ArgumentCaptor<RecoveryChallenge> stored = ArgumentCaptor.forClass(RecoveryChallenge.class);
        verify(challenges).save(stored.capture());
        RecoveryChallenge challenge = stored.getValue();
        assertNotEquals(mail.code(), challenge.getCodeHash());
        when(challenges.findById(OWNER_ID)).thenReturn(Optional.of(challenge));

        assertFalse(service.confirm(new RecoveryConfirmation(MAIL, RECIPE_ID + 1, mail.code()), OWNER_ID));
        assertTrue(service.confirm(new RecoveryConfirmation(MAIL, RECIPE_ID, mail.code()), OWNER_ID));
        assertFalse(service.confirm(new RecoveryConfirmation(MAIL, RECIPE_ID, mail.code()), OWNER_ID));

        ArgumentCaptor<OutboxEvent> event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        assertEquals(OutboxEvent.RECIPE_RESTORE_REQUESTED, event.getValue().getEventType());
    }

    @Test
    void resetsAnActiveAccountPasswordAndConsumesTheCode() {
        AuthorizationEntity account = account();
        when(accounts.findForRecovery(MAIL)).thenReturn(Optional.of(account));
        String code = service.requestPasswordReset(MAIL).orElseThrow().code();
        ArgumentCaptor<RecoveryChallenge> stored = ArgumentCaptor.forClass(RecoveryChallenge.class);
        verify(challenges).save(stored.capture());
        when(challenges.findById(OWNER_ID)).thenReturn(Optional.of(stored.getValue()));

        assertFalse(service.confirm(new RecoveryConfirmation(MAIL, RECIPE_ID, code), OWNER_ID));
        assertTrue(service.resetPassword(MAIL, code, "new-password", "new-password"));
        assertTrue(new BCryptPasswordEncoder(4).matches("new-password", account.getPasswordHash()));
        assertFalse(service.resetPassword(MAIL, code, "other-password", "other-password"));
        verifyNoInteractions(outbox);
    }

    @Test
    void changesPasswordOnlyWithTheCurrentPassword() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        AuthorizationEntity account = account();
        account.setPasswordHash(encoder.encode("current-password"));
        when(accounts.findActiveForUpdate(OWNER_ID)).thenReturn(Optional.of(account));

        assertThrows(com.nomnom.authorization_service.exception.WrongPasswordException.class,
                () -> service.changePassword(OWNER_ID, "wrong-password", "new-password", "new-password"));
        service.changePassword(OWNER_ID, "current-password", "new-password", "new-password");
        assertTrue(encoder.matches("new-password", account.getPasswordHash()));
    }

    @Test
    void rejectsExpiredAccountsAndCrossAccountRecipeRequests() {
        AuthorizationEntity account = account();
        when(accounts.findForRecovery(MAIL)).thenReturn(Optional.of(account));
        assertTrue(service.requestCode(new RecoveryRequest(MAIL, RECIPE_ID), OWNER_ID + 1).isEmpty());

        account.setDeletionId(2L);
        account.setWillRemovedAt(Instant.now().minusSeconds(1));
        assertTrue(service.requestCode(new RecoveryRequest(MAIL, null), null).isEmpty());

        verifyNoInteractions(challenges, outbox);
    }

    private AuthorizationEntity account() {
        return AuthorizationEntity.builder().id(OWNER_ID).mail(MAIL).role(UserRole.DEFAULT).build();
    }

    @Test
    void confirmsAccountRecoveryAndPublishesTheOriginalDeletionId() {
        AuthorizationEntity account = account();
        account.setDeletionId(23L);
        account.setWillRemovedAt(Instant.now().plusSeconds(120));
        when(accounts.findForRecovery(MAIL)).thenReturn(Optional.of(account));
        when(accounts.restoreAccount(OWNER_ID)).thenReturn(1);
        doAnswer(call -> {
            call.getArgument(4, Runnable.class).run();
            return null;
        }).when(lifecycle).apply(eq(LifecycleEventService.USER), eq(OWNER_ID), eq(23L), eq(true), any());

        String code = service.requestCode(new RecoveryRequest(MAIL, null), null).orElseThrow().code();
        ArgumentCaptor<RecoveryChallenge> stored = ArgumentCaptor.forClass(RecoveryChallenge.class);
        verify(challenges).save(stored.capture());
        when(challenges.findById(OWNER_ID)).thenReturn(Optional.of(stored.getValue()));

        assertTrue(service.confirm(new RecoveryConfirmation(MAIL, null, code), null));
        ArgumentCaptor<OutboxEvent> emitted = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(emitted.capture());
        assertEquals(OutboxEvent.USER_RESTORED, emitted.getValue().getEventType());
        assertEquals(new com.nomnom.UserRestoredEvent(OWNER_ID, 23L),
                JsonMapper.builder().build().readValue(emitted.getValue().getPayload(), com.nomnom.UserRestoredEvent.class));
    }
}
