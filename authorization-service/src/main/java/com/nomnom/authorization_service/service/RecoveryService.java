package com.nomnom.authorization_service.service;

import com.nomnom.UserRole;
import com.nomnom.RecipeRestoreRequestedEvent;
import com.nomnom.UserRestoredEvent;
import com.nomnom.authorization_service.dto.RecoveryConfirmation;
import com.nomnom.authorization_service.dto.RecoveryRequest;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.entity.RecoveryChallenge;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import com.nomnom.authorization_service.repository.RecoveryChallengeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RecoveryService {

    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_DELAY = Duration.ofMinutes(1);
    private static final Duration REQUEST_WINDOW = Duration.ofDays(1);
    private static final int MAX_CODES_PER_WINDOW = 5;
    private static final int MAX_ATTEMPTS = 5;
    private static final int CODE_RANGE = 1_000_000;
    private final SecureRandom random = new SecureRandom();

    private final AuthorizationRepository accounts;
    private final RecoveryChallengeRepository challenges;
    private final OutboxEventRepository outbox;
    private final PasswordEncoder encoder;
    private final ObjectMapper objectMapper;
    private final LifecycleEventService lifecycle;

    @Transactional
    public Optional<RecoveryMail> requestCode(RecoveryRequest request, Long ownerId) {
        Instant now = Instant.now();
        AuthorizationEntity account = accounts.findForRecovery(request.mail()).orElse(null);
        if (!canRecover(account, request.recipeId(), ownerId, now)) {
            return Optional.empty();
        }
        RecoveryChallenge challenge = challenges.findById(account.getId()).orElseGet(RecoveryChallenge::new);
        if (challenge.getRequestWindowEndsAt() == null || !challenge.getRequestWindowEndsAt().isAfter(now)) {
            challenge.setRequestWindowEndsAt(now.plus(REQUEST_WINDOW));
            challenge.setCodesIssued(0);
        }
        if (challenge.getCodesIssued() >= MAX_CODES_PER_WINDOW
                || (challenge.getResendAfter() != null && challenge.getResendAfter().isAfter(now))) {
            return Optional.empty();
        }

        String code = String.format(Locale.ROOT, "%06d", random.nextInt(CODE_RANGE));
        challenge.setUserId(account.getId());
        challenge.setRecipeId(request.recipeId());
        challenge.setDeletionId(request.recipeId() == null ? account.getDeletionId() : null);
        challenge.setCodeHash(encoder.encode(code));
        challenge.setExpiresAt(now.plus(CODE_LIFETIME));
        challenge.setResendAfter(now.plus(RESEND_DELAY));
        challenge.setAttemptsLeft(MAX_ATTEMPTS);
        challenge.setCodesIssued(challenge.getCodesIssued() + 1);
        challenges.save(challenge);
        return Optional.of(new RecoveryMail(account.getMail(), code));
    }

    @Transactional
    public boolean confirm(RecoveryConfirmation request, Long ownerId) {
        Instant now = Instant.now();
        AuthorizationEntity account = accounts.findForRecovery(request.mail()).orElse(null);
        if (!canRecover(account, request.recipeId(), ownerId, now)) {
            return false;
        }
        RecoveryChallenge challenge = challenges.findById(account.getId()).orElse(null);
        if (challenge == null || !Objects.equals(challenge.getRecipeId(), request.recipeId())
                || (request.recipeId() == null && !Objects.equals(challenge.getDeletionId(), account.getDeletionId()))
                || !challenge.getExpiresAt().isAfter(now) || challenge.getAttemptsLeft() == 0) {
            return false;
        }
        if (!encoder.matches(request.code(), challenge.getCodeHash())) {
            challenge.setAttemptsLeft(challenge.getAttemptsLeft() - 1);
            return false;
        }

        challenge.setAttemptsLeft(0);
        if (request.recipeId() == null) {
            if (accounts.restoreAccount(account.getId()) == 0) {
                return false;
            }
            lifecycle.apply(LifecycleEventService.USER, account.getId(), account.getDeletionId(), true,
                    () -> enqueue(account.getId(), OutboxEvent.USER_RESTORED,
                            new UserRestoredEvent(account.getId(), account.getDeletionId())));
        } else {
            enqueue(request.recipeId(), OutboxEvent.RECIPE_RESTORE_REQUESTED,
                    new RecipeRestoreRequestedEvent(request.recipeId(), account.getId(), challenge.getExpiresAt().minus(CODE_LIFETIME)));
        }
        return true;
    }

    private boolean canRecover(AuthorizationEntity account, Long recipeId, Long ownerId, Instant now) {
        if (account == null) {
            return false;
        }
        if (recipeId == null) {
            return account.getDeletionId() != null && account.getWillRemovedAt() != null && account.getWillRemovedAt().isAfter(now);
        }
        return account.getId().equals(ownerId) && account.getWillRemovedAt() == null && !account.isBanned()
                && account.getRole() != UserRole.BANNED
                && account.getRole() != UserRole.REMOVED;
    }

    private void enqueue(Long targetId, String eventType, Object payload) {
        OutboxEvent event = new OutboxEvent();
        event.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        event.setAggregateId(targetId);
        event.setEventType(eventType);
        event.setPayload(objectMapper.writeValueAsString(payload));
        outbox.save(event);
    }

    public record RecoveryMail(String address, String code) {
    }
}
