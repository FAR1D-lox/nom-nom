package com.nomnom.authorization_service.service.impl;

import org.springframework.security.access.AccessDeniedException;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.UserRegisteredEvent;
import com.nomnom.UserRole;
import com.nomnom.authorization_service.dto.LoginRequest;
import com.nomnom.authorization_service.dto.LoginResponse;
import com.nomnom.authorization_service.dto.RegisterRequest;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.entity.OutboxEvent;
import com.nomnom.authorization_service.exception.EntityAlreadyExistsException;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.repository.OutboxEventRepository;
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

    @Transactional
    public LoginResponse register(RegisterRequest request) {
        if (authorizationRepository.existsIncludingRemoved(request.username(), request.mail())) {
            throw new EntityAlreadyExistsException("User with username " + request.username() +
                    " or with mail " + request.mail() + " already exists");
        }

        AuthorizationEntity user = AuthorizationEntity
                .builder()
                .username(request.username())
                .mail(request.mail())
                .role(UserRole.DEFAULT)
                .passwordHash(encoder.encode(request.password())).build();
        AuthorizationEntity savedUser = authorizationRepository.save(user);

        UserRegisteredEvent event = new UserRegisteredEvent(
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getRole());

        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        outboxEvent.setAggregateId(savedUser.getId());
        outboxEvent.setEventType(OutboxEvent.USER_REGISTERED);
        outboxEvent.setPayload(objectMapper.writeValueAsString(event));

        outboxEventRepository.save(outboxEvent);

        String token = jwtService.generateToken(user.getId(), user.getRole().name());
        return new LoginResponse(token);
    }

    public LoginResponse login(LoginRequest request) {
        AuthorizationEntity user = authorizationRepository.findByUsername(request.username())
                .orElseThrow(() -> new UserNotFoundException("User not found with username: " + request.username()));

        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            throw new WrongPasswordException("Wrong password");
        }

        if (user.isBanned() || user.getRole() == UserRole.BANNED) {
            throw new AccessDeniedException("Account is banned");
        }

        String token = jwtService.generateToken(user.getId(), user.getRole().name());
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
