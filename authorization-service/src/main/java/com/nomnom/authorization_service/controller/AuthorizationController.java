package com.nomnom.authorization_service.controller;

import com.nomnom.authorization_service.dto.AuthorizationDto;
import com.nomnom.authorization_service.dto.ChangePasswordRequest;
import com.nomnom.authorization_service.dto.EditIdentityRequest;
import com.nomnom.authorization_service.service.RecoveryService;
import org.springframework.http.ResponseEntity;
import com.nomnom.authorization_service.dto.LoginRequest;
import com.nomnom.authorization_service.dto.LoginResponse;
import com.nomnom.authorization_service.dto.RegisterRequest;
import com.nomnom.UserRole;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.service.AuthorizationService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@AllArgsConstructor
@RequestMapping("/auth")
public class AuthorizationController {

    private final AuthorizationService service;
    private final RecoveryService recoveryService;

    @PostMapping("/register")
    public LoginResponse registration(@Valid @RequestBody RegisterRequest request) {
        log.info("Method 'Register' is called");
        return service.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @PatchMapping("/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        Long userId = Long.parseLong(userDetails.getUsername());
        recoveryService.changePassword(userId, request.currentPassword(), request.newPassword(), request.repeatedPassword());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/profile")
    public AuthorizationDto editIdentity(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody EditIdentityRequest request
    ) {
        Long userId = Long.parseLong(userDetails.getUsername());
        return toAuthorizationDto(service.editIdentity(userId, request));
    }

    @GetMapping("/me")
    public AuthorizationDto getInfo(@AuthenticationPrincipal UserDetails userDetails) {
        Long userId = Long.parseLong(userDetails.getUsername());
        return toAuthorizationDto(service.getUserById(userId));
    }

    private AuthorizationDto toAuthorizationDto(AuthorizationEntity user) {
        return new AuthorizationDto(
                user.getId(),
                user.getUsername(),
                user.getMail(),
                user.isBanned() ? UserRole.BANNED : user.getRole()
        );
    }



}
