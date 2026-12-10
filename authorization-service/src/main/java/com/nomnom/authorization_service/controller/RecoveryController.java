package com.nomnom.authorization_service.controller;

import org.springframework.beans.factory.annotation.Value;
import com.nomnom.authorization_service.service.impl.JwtServiceImpl;
import org.springframework.http.HttpHeaders;
import com.nomnom.authorization_service.dto.RecoveryConfirmation;
import com.nomnom.authorization_service.dto.RecoveryRequest;
import com.nomnom.authorization_service.service.RecoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
    private final JwtServiceImpl jwt;

    @Value("${app.recovery.mail-from:no-reply@nomnom.local}")
    private String mailFrom;

    @PostMapping("/code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestCode(@Valid @RequestBody RecoveryRequest request,
                            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        Long ownerId = request.recipeId() == null ? null : jwt.requireUserId(authorization);
        service.requestCode(request, ownerId).ifPresent(recovery -> {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(recovery.address());
            message.setSubject("Nom Nom recovery code");
            message.setText("Your recovery code is " + recovery.code() + ". It expires in 10 minutes.");
            mailSender.send(message);
        });
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void confirm(@Valid @RequestBody RecoveryConfirmation request,
                        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        Long ownerId = request.recipeId() == null ? null : jwt.requireUserId(authorization);
        if (!service.confirm(request, ownerId)) {
            throw new InvalidRecoveryCodeException();
        }
    }
}
