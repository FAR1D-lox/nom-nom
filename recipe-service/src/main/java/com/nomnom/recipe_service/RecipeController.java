package com.nomnom.recipe_service;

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

    private RecipeService service;

    @RequestMapping("/show/{recipeId}")
    public RecipeResponseDto showRecipe(
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'showRecipe'");
        return service.getRecipe(recipeId);
    }

    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/edit/{recipeId}")
    public RecipeResponseDto editRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'editRecipe'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.editRecipe(userId, recipeId);
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/add/{recipeId}")
    public RecipeResponseDto addRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'addRecipe'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.addRecipe(userId, recipeId);
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/remove/{recipeId}")
    public boolean removeRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'removeRecipe'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.removeRecipe(userId, recipeId);
    }

}
