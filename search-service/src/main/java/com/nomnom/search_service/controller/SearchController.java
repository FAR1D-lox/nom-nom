package com.nomnom.search_service.controller;

import com.nomnom.search_service.mapper.RequestSearchRecipeIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchRecipeDto;
import com.nomnom.search_service.mapper.ResponseSearchUserDto;
import com.nomnom.search_service.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping("/search")
public class SearchController {

    private final SearchService service;

    @GetMapping("ingredients/by-title")
    public List<ResponseSearchIngredientDto> showIngredientsByTitle(
            @RequestParam String title,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("Called 'showIngredientsByTitle'");
        return service.getIngredientsByTitle(title, page, size);
    }

    @GetMapping("recipes/by-title")
    public List<ResponseSearchRecipeDto> showRecipesByTitle(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam String title,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showRecipesByTitle'");
        return canModerate(userDetails) ? service.getRecipesByTitle(title, offset, size, true)
                : service.getRecipesByTitle(title, offset, size);
    }

    @GetMapping("recipes/by-ingredient/{ingredientId}")
    public List<ResponseSearchRecipeDto> showRecipesByIngredient(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("ingredientId") Long ingredientId,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("Called 'showRecipesByIngredient'");
        return canModerate(userDetails) ? service.getRecipesByIngredients(List.of(ingredientId), offset, size, true)
                : service.getRecipesByIngredient(ingredientId, offset, size);
    }

    @PostMapping("recipes/by-stock")
    public List<ResponseSearchRecipeDto> showRecipesByAvailableIngredients(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody List<RequestSearchRecipeIngredientDto> ingredients,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showRecipesByAvailableIngredients'");
        return canModerate(userDetails) ? service.getRecipesByAvailableIngredients(ingredients, offset, size, true)
                : service.getRecipesByAvailableIngredients(ingredients, offset, size);
    }

    @GetMapping("recipes/by-ingredients")
    public List<ResponseSearchRecipeDto> showRecipesByIngredients(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam List<Long> ingredientIds,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size) {
        return canModerate(userDetails) ? service.getRecipesByIngredients(ingredientIds, offset, size, true)
                : service.getRecipesByIngredients(ingredientIds, offset, size);
    }

    @GetMapping("users/by-name")
    public List<ResponseSearchUserDto> showUsersByName(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam String name,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showUsersByName'");
        if (userDetails == null) {
            return service.getUsersByName(name, offset, size);
        }
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.getUsersByName(name, offset, size, userId, canModerate(userDetails));
    }

    private boolean canModerate(UserDetails userDetails) {
        return userDetails != null && userDetails.getAuthorities().stream()
                .anyMatch(role -> "ROLE_ADMIN".equals(role.getAuthority()) || "ROLE_MODERATOR".equals(role.getAuthority()));
    }
}
