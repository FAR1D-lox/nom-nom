package com.nomnom.user_service.controller;

import org.springframework.http.HttpStatus;
import com.nomnom.user_service.mapper.RequestEditUserProfileDto;
import com.nomnom.user_service.mapper.ResponseUserProfileDto;
import com.nomnom.user_service.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    public ResponseUserProfileDto showOtherProfile(@PathVariable Long userId) {
        log.info("Called 'showOtherProfile'");
        return service.getProfile(userId);
    }

    //Переделать на пагинацию
    @GetMapping("/profile/show/all")
    public List<ResponseUserProfileDto> showAll() {
        log.info("Called 'showAll'");
        return service.getAllProfiles();
    }

    @PostMapping("/profile/edit/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseUserProfileDto editMyProfile(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody RequestEditUserProfileDto edit) {
        log.info("Called 'editMyProfile'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.editProfile(userId, edit, false);
    }

    @PostMapping("/profile/edit/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseUserProfileDto editOtherProfile(
            @PathVariable Long userId,
            @RequestBody RequestEditUserProfileDto edit) {
        log.info("Called 'editOtherProfile");
        return service.editProfile(userId, edit, true);
    }

    @GetMapping("/subscribers/show/me")
    @PreAuthorize("isAuthenticated()")
    public List<ResponseUserProfileDto> showMySubscribers(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(name = "pageSize", required = false) Integer pageSize,
            @RequestParam(name = "pageNumber", required = false) Integer pageNumber
    ) {
        log.info("Called 'showMySubscribers'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.getSubscribers(userId, pageSize, pageNumber);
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
        return service.getSubscriptions(userId, userId, pageSize, pageNumber);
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
        Long myId = Long.parseLong(userDetails.getUsername());
        return service.getSubscriptions(myId, otherId, pageSize, pageNumber);
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/subscriptions/add/{otherId}")
    public void addSubscription(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("otherId") Long otherId
    ) {
        log.info("Called 'addSubscription'");
        Long myId = Long.parseLong(userDetails.getUsername());
        service.addSubscription(myId, otherId);
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/subscriptions/remove/{otherId}")
    public void removeSubscription(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("otherId") Long otherId
    ) {
        log.info("Called 'removeSubscription'");
        Long myId = Long.parseLong(userDetails.getUsername());
        service.removeSubscription(myId, otherId);
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/profile/remove/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMyProfile(@AuthenticationPrincipal UserDetails userDetails) {
        service.removeProfile(Long.parseLong(userDetails.getUsername()));
    }
}
