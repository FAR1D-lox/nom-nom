package com.nomnom.authorization_service.controller;

import com.nomnom.authorization_service.dto.RegisterRequest;
import com.nomnom.authorization_service.service.impl.AuthorizationServiceImpl;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/moderation")
public class ModeratorController {

    private final AuthorizationServiceImpl service;

    @PostMapping("/moderators")
    public ResponseEntity<CreatedModerator> createModerator(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody RegisterRequest request
    ) {
        Long userId = Long.parseLong(userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreatedModerator(service.createModerator(userId, request)));
    }

    public record CreatedModerator(Long id) {
    }
}
