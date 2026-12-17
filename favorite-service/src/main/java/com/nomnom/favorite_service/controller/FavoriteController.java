package com.nomnom.favorite_service.controller;

import com.nomnom.favorite_service.mapper.RequestAddFavoriteDto;
import com.nomnom.favorite_service.mapper.ResponseListFavoriteDto;
import com.nomnom.favorite_service.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/favorites")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService service;

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/all")
    public List<ResponseListFavoriteDto> showFavoriteList(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called showFavoriteList");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.getFavoriteList(userId, cursor, size);
    }

    @GetMapping("/users/{userId}")
    public List<ResponseListFavoriteDto> showUserFavoriteList(
            @PathVariable("userId") Long userId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showUserFavoriteList'");
        return service.getFavoriteList(userId, cursor, size);
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/add")
    public void addFavorite(
            @RequestBody RequestAddFavoriteDto addDto,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        log.info("Called addFavorite");
        Long userId = Long.parseLong(userDetails.getUsername());
        service.addFavorite(addDto, userId);
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/{recipeId}")
    public void removeFavorite(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called removeFavorite");
        Long userId = Long.parseLong(userDetails.getUsername());
        service.removeFavorite(userId, recipeId);
    }
}
