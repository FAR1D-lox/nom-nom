package com.nomnom.authorization_service.controller;

import org.springframework.http.MediaType;
import com.nomnom.authorization_service.service.UserModerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class UserModerationController {

    private final UserModerationService service;

    @GetMapping(value = "/session/role", produces = MediaType.TEXT_PLAIN_VALUE)
    public String currentRole(@AuthenticationPrincipal UserDetails userDetails) {
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.currentRole(userId).name();
    }

    @PatchMapping("/moderation/{userId}/ban")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public ResponseEntity<Void> ban(@AuthenticationPrincipal UserDetails userDetails, @PathVariable("userId") Long targetUserId) {
        Long userId = Long.parseLong(userDetails.getUsername());
        service.setBanned(userId, targetUserId, true);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/moderation/{userId}/unban")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public ResponseEntity<Void> unban(@AuthenticationPrincipal UserDetails userDetails, @PathVariable("userId") Long targetUserId) {
        Long userId = Long.parseLong(userDetails.getUsername());
        service.setBanned(userId, targetUserId, false);
        return ResponseEntity.noContent().build();
    }
}
