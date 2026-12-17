package com.nomnom.user_service.controller;

import com.nomnom.UserRole;
import com.nomnom.user_service.mapper.RequestEditUserProfileDto;
import com.nomnom.user_service.mapper.ResponseUserProfileDto;
import com.nomnom.user_service.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping("/users")
public class UserController {

    private final UserService service;

    @GetMapping("/profile/show/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseUserProfileDto showMyProfile(@AuthenticationPrincipal UserDetails userDetails) {
        log.info("Called 'showMyProfile'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.getProfile(userId);
    }

    @GetMapping("/profile/show/{userId}")
    public ResponseUserProfileDto showOtherProfile(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("userId") Long profileUserId
    ) {
        log.info("Called 'showOtherProfile'");
        Long userId = userDetails == null ? null : Long.parseLong(userDetails.getUsername());
        return service.getProfile(profileUserId, userId, canModerate(userDetails));
    }

    //Переделать на пагинацию
    @GetMapping("/profile/show/all")
    public List<ResponseUserProfileDto> showAll(@AuthenticationPrincipal UserDetails userDetails) {
        log.info("Called 'showAll'");
        return filterVisibleProfiles(service.getAllProfiles(), userDetails);
    }

    @PostMapping("/profile/edit/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseUserProfileDto editMyProfile(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody RequestEditUserProfileDto edit) {
        log.info("Called 'editMyProfile'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.editProfile(userId, edit, false);
    }

    @PostMapping("/profile/edit/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseUserProfileDto editOtherProfile(
            @PathVariable Long userId,
            @Valid @RequestBody RequestEditUserProfileDto edit) {
        log.info("Called 'editOtherProfile");
        return service.editProfile(userId, edit, true);
    }

    @GetMapping("/subscribers/show/me")
    @PreAuthorize("isAuthenticated()")
    public List<ResponseUserProfileDto> showMySubscribers(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(name = "pageSize", defaultValue = "100") Integer pageSize,
            @RequestParam(name = "pageNumber", required = false) Integer pageNumber
    ) {
        log.info("Called 'showMySubscribers'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return filterVisibleProfiles(service.getSubscribers(userId, pageSize, pageNumber), userDetails);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/subscriptions/show/me")
    public List<ResponseUserProfileDto> showMySubscriptions(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(name = "pageSize", required = false) Integer pageSize,
            @RequestParam(name = "pageNumber", required = false) Integer pageNumber
    ) {
        log.info("Called 'showMySubscriptions'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return filterVisibleProfiles(service.getSubscriptions(userId, userId, pageSize, pageNumber), userDetails);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/subscriptions/show/{otherId}")
    public List<ResponseUserProfileDto> showOtherSubscriptions(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long otherId,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @RequestParam(value = "pageNumber", required = false) Integer pageNumber
    ) {
        log.info("Called 'showOtherSubscriptions'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return filterVisibleProfiles(service.getSubscriptions(userId, otherId, pageSize, pageNumber), userDetails);
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/subscriptions/add/{otherId}")
    public void addSubscription(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("otherId") Long otherId
    ) {
        log.info("Called 'addSubscription'");
        Long userId = Long.parseLong(userDetails.getUsername());
        service.addSubscription(userId, otherId);
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/subscriptions/remove/{otherId}")
    public void removeSubscription(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("otherId") Long otherId
    ) {
        log.info("Called 'removeSubscription'");
        Long userId = Long.parseLong(userDetails.getUsername());
        service.removeSubscription(userId, otherId);
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/profile/remove/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMyProfile(@AuthenticationPrincipal UserDetails userDetails) {
        Long userId = Long.parseLong(userDetails.getUsername());
        service.removeProfile(userId);
    }

    private List<ResponseUserProfileDto> filterVisibleProfiles(
            List<ResponseUserProfileDto> profiles, UserDetails userDetails
    ) {
        if (canModerate(userDetails)) {
            return profiles;
        }
        Long userId = userDetails == null ? null : Long.parseLong(userDetails.getUsername());
        return profiles.stream()
                .filter(profile -> profile.role() != UserRole.BANNED || profile.id().equals(userId))
                .toList();
    }

    private boolean canModerate(UserDetails userDetails) {
        return userDetails != null && userDetails.getAuthorities().stream()
                .anyMatch(role -> "ROLE_ADMIN".equals(role.getAuthority()) || "ROLE_MODERATOR".equals(role.getAuthority()));
    }

}
