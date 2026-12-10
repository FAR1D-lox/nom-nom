package com.nomnom.authorization_service.controller;

import org.springframework.http.MediaType;
import com.nomnom.authorization_service.service.UserModerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class UserModerationController {

    private final UserModerationService service;

    @GetMapping(value = "/session/role", produces = MediaType.TEXT_PLAIN_VALUE)
    public String currentRole(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.currentRole(authorization).name();
    }

    @PatchMapping("/moderation/{userId}/ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ban(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable Long userId) {
        service.setBanned(authorization, userId, true);
    }

    @PatchMapping("/moderation/{userId}/unban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unban(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable Long userId) {
        service.setBanned(authorization, userId, false);
    }
}
