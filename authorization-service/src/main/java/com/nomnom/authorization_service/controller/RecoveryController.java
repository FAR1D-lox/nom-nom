package com.nomnom.authorization_service.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import com.nomnom.authorization_service.dto.RecoveryConfirmation;
import com.nomnom.authorization_service.dto.PasswordResetConfirmation;
import com.nomnom.authorization_service.dto.PasswordResetRequest;
import com.nomnom.authorization_service.dto.RecoveryRequest;
import com.nomnom.authorization_service.service.RecoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;
import com.nomnom.authorization_service.exception.InvalidRecoveryCodeException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/recovery")
public class RecoveryController {

    private final RecoveryService service;
    private final JavaMailSender mailSender;

    @Value("${app.recovery.mail-from:no-reply@nomnom.local}")
    private String mailFrom;

    @PostMapping("/code")
    public ResponseEntity<Void> requestCode(@Valid @RequestBody RecoveryRequest request,
                            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = request.recipeId() == null ? null : requireOwnerId(userDetails);
        service.requestCode(request, userId).ifPresent(this::sendRecoveryCode);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/confirm")
    public ResponseEntity<Void> confirm(@Valid @RequestBody RecoveryConfirmation request,
                        @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = request.recipeId() == null ? null : requireOwnerId(userDetails);
        if (!service.confirm(request, userId)) {
            throw new InvalidRecoveryCodeException();
        }
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/password/code")
    public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        service.requestPasswordReset(request.mail()).ifPresent(this::sendRecoveryCode);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/password/confirm")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetConfirmation request) {
        if (!service.resetPassword(request.mail(), request.code(), request.newPassword(), request.repeatedPassword())) {
            throw new InvalidRecoveryCodeException();
        }
        return ResponseEntity.noContent().build();
    }

    private void sendRecoveryCode(RecoveryService.RecoveryMail recovery) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(recovery.address());
        message.setSubject("Nom Nom recovery code");
        message.setText("Your recovery code is " + recovery.code() + ". It expires in 10 minutes.");
        mailSender.send(message);
    }

    private Long requireOwnerId(UserDetails userDetails) {
        if (userDetails == null) {
            throw new BadCredentialsException("Bearer token is required");
        }
        Long userId = Long.parseLong(userDetails.getUsername());
        return userId;
    }
}
