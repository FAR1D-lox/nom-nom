package com.nomnom.recipe_service.controller;

import com.nomnom.recipe_service.mapper.RequestRecipeAddDto;
import com.nomnom.recipe_service.mapper.RequestRecipeEditDto;
import com.nomnom.recipe_service.mapper.ResponseRecipeDto;
import com.nomnom.recipe_service.mapper.ResponseRecipeListDto;
import com.nomnom.recipe_service.service.RecipeMediaService.MediaFile;
import com.nomnom.recipe_service.service.RecipeMediaService.RecipeMediaKind;
import com.nomnom.recipe_service.service.RecipeMediaService;
import com.nomnom.recipe_service.service.RecipeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/recipes")
@Slf4j
public class RecipeController {

    private final RecipeService service;
    private final RecipeMediaService recipeMediaService;

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PutMapping(value = "/media/{recipeId}/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UploadedMedia uploadRecipeMedia(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("kind") RecipeMediaKind mediaKind,
            @RequestPart("file") MultipartFile file
    ) {
        Long userId = Long.parseLong(userDetails.getUsername());
        return new UploadedMedia(recipeMediaService.uploadRecipeMedia(recipeId, userId, mediaKind, file, isModerator(userDetails)));
    }

    @GetMapping("/media/{recipeId}/{kind}")
    public ResponseEntity<Resource> showRecipeMedia(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("kind") RecipeMediaKind mediaKind
    ) {
        MediaFile media = recipeMediaService.getRecipeMedia(recipeId, isModerator(userDetails), mediaKind);
        return ResponseEntity.ok()
                .contentType(media.type())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(media.resource());
    }

    public record UploadedMedia(String url) {
    }

    @GetMapping("/show/{recipeId}")
    public ResponseRecipeDto showRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId
    ) {
        log.info("Called 'showRecipe'");
        Long userId = userDetails == null ? null : Long.parseLong(userDetails.getUsername());
        return service.getRecipe(recipeId, userId, isModerator(userDetails));
    }

    @GetMapping("/by-author/{authorId}")
    public List<ResponseRecipeListDto> showRecipesByAuthor(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("authorId") Long authorId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showRecipesByAuthor'");
        Long userId = userDetails == null ? null : Long.parseLong(userDetails.getUsername());
        return service.getRecipesByAuthor(authorId, userId, cursor, size, isModerator(userDetails));
    }

    private boolean isModerator(UserDetails userDetails) {
        return userDetails != null && userDetails.getAuthorities().stream()
                .anyMatch(role -> "ROLE_ADMIN".equals(role.getAuthority()) || "ROLE_MODERATOR".equals(role.getAuthority()));
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PatchMapping("/edit/{recipeId}")
    public ResponseRecipeDto editRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId,
            @Valid @RequestBody RequestRecipeEditDto editDto
    ) {
        log.info("Called 'editRecipe'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.editRecipe(userId, recipeId, editDto, isModerator(userDetails));
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PostMapping("/add")
    public ResponseRecipeDto addRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody RequestRecipeAddDto addDto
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
