package com.nomnom.authorization_service.service.impl;

import org.springframework.security.access.AccessDeniedException;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.UserRegisteredEvent;
import com.nomnom.UserRole;
import com.nomnom.authorization_service.dto.LoginRequest;
import com.nomnom.authorization_service.dto.EditIdentityRequest;
import com.nomnom.authorization_service.dto.LoginResponse;
import com.nomnom.authorization_service.dto.RegisterRequest;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.exception.EntityAlreadyExistsException;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
import com.nomnom.authorization_service.repository.RecoveryChallengeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import com.nomnom.authorization_service.service.AuthorizationService;
import com.nomnom.authorization_service.exception.UserNotFoundException;
import com.nomnom.authorization_service.exception.WrongPasswordException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthorizationServiceImpl implements AuthorizationService {

    private final AuthorizationRepository authorizationRepository;
    private final JwtServiceImpl jwtService;
    private final PasswordEncoder encoder;
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;
    private final RecoveryChallengeRepository recoveryChallengeRepository;

    @Transactional
    public LoginResponse register(RegisterRequest request) {
        authorizationRepository.claimAccountSetup();
        AuthorizationEntity user = createAccount(request, UserRole.DEFAULT);
        return new LoginResponse(jwtService.generateToken(user.getId(), user.getRole().name()));
    }

    @Transactional
    public Long createModerator(Long actorId, RegisterRequest request) {
        AuthorizationEntity actor = authorizationRepository.findActiveForUpdate(actorId)
                .orElseThrow(() -> new AccessDeniedException("Administrator access is required"));
        if (actor.isBanned() || actor.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Administrator access is required");
        }
        return createAccount(request, UserRole.MODERATOR).getId();
    }

    @Transactional
    public void bootstrapAdmin(RegisterRequest request) {
        if (authorizationRepository.claimAccountSetup() == 1 && !authorizationRepository.hasAccounts()) {
            createAccount(request, UserRole.ADMIN);
        }
    }

    private AuthorizationEntity createAccount(RegisterRequest request, UserRole role) {
        if (authorizationRepository.existsIncludingRemoved(request.username(), request.mail())) {
            throw new EntityAlreadyExistsException("User with username " + request.username() +
                    " or with mail " + request.mail() + " already exists");
        }

        AuthorizationEntity user = AuthorizationEntity
                .builder()
                .username(request.username())
                .mail(request.mail())
                .role(role)
                .passwordHash(encoder.encode(request.password())).build();
        AuthorizationEntity savedUser = authorizationRepository.save(user);

        enqueueProfileChange(savedUser);
        return savedUser;
    }

    @Override
    @Transactional
    public AuthorizationEntity editIdentity(Long userId, EditIdentityRequest request) {
        AuthorizationEntity account = authorizationRepository.findActiveForUpdate(userId)
                .orElseThrow(() -> new UserNotFoundException("Account is unavailable"));
        if (authorizationRepository.existsForOtherAccount(userId, request.username(), request.mail())) {
            throw new EntityAlreadyExistsException("Username or email is already in use");
        }
        if (!account.getMail().equals(request.mail())) {
            recoveryChallengeRepository.deleteById(userId);
        }
        account.setUsername(request.username());
        account.setMail(request.mail());
        try {
            authorizationRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new EntityAlreadyExistsException("Username or email is already in use");
        }
        enqueueProfileChange(account);
        return account;
    }

    private void enqueueProfileChange(AuthorizationEntity account) {
        UserRegisteredEvent event = new UserRegisteredEvent(
                account.getId(), account.getUsername(), account.getRole(), account.getMail(), null);

        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        outboxEvent.setAggregateId(account.getId());
        outboxEvent.setEventType(OutboxEvent.USER_REGISTERED);
        outboxEvent.setPayload(objectMapper.writeValueAsString(event));

        outboxEventRepository.save(outboxEvent);
    }

    public LoginResponse login(LoginRequest request) {
        AuthorizationEntity user = authorizationRepository.findByUsername(request.username())
                .orElseThrow(() -> new WrongPasswordException("Invalid username or password"));

        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            throw new WrongPasswordException("Invalid username or password");
        }

        UserRole role = user.isBanned() ? UserRole.BANNED : user.getRole();
        String token = jwtService.generateToken(user.getId(), role.name());
        return new LoginResponse(token);
    }

    public AuthorizationEntity getUserById(Long userId) {
        return authorizationRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with userId: " + userId));
    }

    @Override
    @Transactional
    public void removeUser(Long userId, Long deletionId) {
        authorizationRepository.markRemoved(userId, Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD), deletionId);
    }
}
