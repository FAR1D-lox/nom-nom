package com.nomnom.recipe_service.controller;

import com.nomnom.recipe_service.mapper.RequestRecipeAddDto;
import com.nomnom.recipe_service.mapper.RequestRecipeEditDto;
import com.nomnom.recipe_service.mapper.ResponseRecipeDto;
import com.nomnom.recipe_service.service.RecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/recipes")
@Slf4j
public class RecipeController {

    private final RecipeService service;

    @GetMapping("/show/{recipeId}")
    public ResponseRecipeDto showRecipe(
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'showRecipe'");
        return service.getRecipe(recipeId);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PatchMapping("/edit/{recipeId}")
    public ResponseRecipeDto editRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId,
            @RequestBody RequestRecipeEditDto editDto
    ) {
        log.info("Called 'editRecipe'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.editRecipe(userId, recipeId, editDto);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PostMapping("/add")
    public ResponseRecipeDto addRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody RequestRecipeAddDto addDto
    ) {
        log.info("Called 'addRecipe'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.addRecipe(userId, addDto);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @DeleteMapping("/remove/{recipeId}")
    public void removeRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'removeRecipe'");
        Long userId = Long.parseLong(userDetails.getUsername());
        service.removeRecipe(userId, recipeId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PatchMapping("/ban/{recipeId}")
    public void banRecipe(
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'banRecipe'");
        service.banRecipe(recipeId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PatchMapping("/unban/{recipeId}")
    public void unbanRecipe(
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'unbanRecipe'");
        service.unbanRecipe(recipeId);
    }

}
