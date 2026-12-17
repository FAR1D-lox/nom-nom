package com.nomnom.authorization_service.service;

import com.nomnom.UserRole;
import com.nomnom.RecipeRestoreRequestedEvent;
import com.nomnom.UserRestoredEvent;
import com.nomnom.authorization_service.dto.RecoveryConfirmation;
import com.nomnom.authorization_service.dto.RecoveryRequest;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.entity.RecoveryChallenge;
import com.nomnom.authorization_service.exception.UserNotFoundException;
import com.nomnom.authorization_service.exception.WrongPasswordException;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import com.nomnom.authorization_service.repository.RecoveryChallengeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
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
        return createChallenge(account, request.recipeId(), false, now);
    }

    @Transactional
    public Optional<RecoveryMail> requestPasswordReset(String mail) {
        AuthorizationEntity account = accounts.findForRecovery(mail).orElse(null);
        if (account == null || account.getWillRemovedAt() != null) {
            return Optional.empty();
        }
        return createChallenge(account, null, true, Instant.now());
    }

    private Optional<RecoveryMail> createChallenge(
            AuthorizationEntity account, Long recipeId, boolean passwordReset, Instant now
    ) {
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
        challenge.setRecipeId(recipeId);
        challenge.setPasswordReset(passwordReset);
        challenge.setDeletionId(recipeId == null && !passwordReset ? account.getDeletionId() : null);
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
        if (challenge == null || Boolean.TRUE.equals(challenge.getPasswordReset())
                || !Objects.equals(challenge.getRecipeId(), request.recipeId())
                || (request.recipeId() == null && !Objects.equals(challenge.getDeletionId(), account.getDeletionId()))
                || !challenge.getExpiresAt().isAfter(now) || challenge.getAttemptsLeft() == 0) {
            return false;
        }
        if (!verifyCode(challenge, request.code())) {
            return false;
        }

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

    @Transactional
    public boolean resetPassword(String mail, String code, String newPassword, String repeatedPassword) {
        validateNewPassword(newPassword, repeatedPassword);
        AuthorizationEntity account = accounts.findForRecovery(mail).orElse(null);
        if (account == null || account.getWillRemovedAt() != null) {
            return false;
        }
        RecoveryChallenge challenge = challenges.findById(account.getId()).orElse(null);
        if (challenge == null || !Boolean.TRUE.equals(challenge.getPasswordReset())
                || !challenge.getExpiresAt().isAfter(Instant.now()) || challenge.getAttemptsLeft() <= 0
                || !verifyCode(challenge, code)) {
            return false;
        }
        account.setPasswordHash(encoder.encode(newPassword));
        return true;
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword, String repeatedPassword) {
        validateNewPassword(newPassword, repeatedPassword);
        AuthorizationEntity account = accounts.findActiveForUpdate(userId)
                .orElseThrow(() -> new UserNotFoundException("Account is unavailable"));
        if (!encoder.matches(currentPassword, account.getPasswordHash())) {
            throw new WrongPasswordException("Invalid current password");
        }
        account.setPasswordHash(encoder.encode(newPassword));
        challenges.findById(userId).filter(challenge -> Boolean.TRUE.equals(challenge.getPasswordReset()))
                .ifPresent(challenge -> challenge.setAttemptsLeft(0));
    }

    private void validateNewPassword(String newPassword, String repeatedPassword) {
        if (!newPassword.equals(repeatedPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes");
        }
    }

    private boolean verifyCode(RecoveryChallenge challenge, String code) {
        if (code.length() != 6 || !code.chars().allMatch(character -> character >= '0' && character <= '9')) {
            return false;
        }
        if (!encoder.matches(code, challenge.getCodeHash())) {
            challenge.setAttemptsLeft(challenge.getAttemptsLeft() - 1);
            return false;
        }
        challenge.setAttemptsLeft(0);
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
