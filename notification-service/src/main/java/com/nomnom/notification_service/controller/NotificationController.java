package com.nomnom.notification_service.controller;

import com.nomnom.notification_service.service.NotificationService;
import com.nomnom.notification_service.mapper.ResponseNotificationDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RequestMapping("/notifications")
@RequiredArgsConstructor
@RestController
public class NotificationController {

    private final NotificationService service;

    @GetMapping("/all")
    @PreAuthorize("isAuthenticated()")
    public List<ResponseNotificationDto> getNotifications(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size) {
        log.info("Called 'getNotifications'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.getNotifications(userId, cursor, size);
    }
}
