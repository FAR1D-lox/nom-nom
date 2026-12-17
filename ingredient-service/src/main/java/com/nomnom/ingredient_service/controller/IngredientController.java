package com.nomnom.ingredient_service.controller;

import com.nomnom.ingredient_service.mapper.RequestAddIngredientDto;
import com.nomnom.ingredient_service.mapper.RequestEditIngredientDto;
import com.nomnom.ingredient_service.mapper.ResponseIngredientDto;
import com.nomnom.ingredient_service.service.IngredientService;
import com.nomnom.ingredient_service.service.IngredientImageService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/ingredients")
@RequiredArgsConstructor
@Slf4j
public class IngredientController {

    private final IngredientService service;
    private final IngredientImageService imageService;

    @GetMapping("/show/{ingredientId}")
    public ResponseIngredientDto showIngredient(
            @PathVariable Long ingredientId
    ) {
        log.info("Called 'showIngredient");
        return service.getIngredient(ingredientId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PatchMapping(value = "/edit/{ingredientId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseIngredientDto editIngredient(
            @PathVariable("ingredientId") Long ingredientId,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            @RequestPart(value = "file", required = false) MultipartFile file
    ) {
        log.info("Called 'editIngredient'");
        if (file == null) {
            return service.editIngredient(ingredientId, new RequestEditIngredientDto(title, description, null));
        }
        String previewUrl = imageService.storeImage(file);
        try {
            return service.editIngredient(ingredientId, new RequestEditIngredientDto(title, description, previewUrl));
        } catch (RuntimeException exception) {
            imageService.deleteImage(previewUrl);
            throw exception;
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PostMapping(value = "/add", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseIngredientDto addIngredient(
            @RequestParam @NotBlank String title,
            @RequestParam @NotBlank String description,
            @RequestPart("file") MultipartFile file
    ) {
        log.info("Called 'addIngredient'");
        String previewUrl = imageService.storeImage(file);
        try {
            return service.addIngredient(new RequestAddIngredientDto(title, description, previewUrl));
        } catch (RuntimeException exception) {
            imageService.deleteImage(previewUrl);
            throw exception;
        }
    }

    @GetMapping("/images/{imageId}")
    public ResponseEntity<Resource> showIngredientImage(@PathVariable("imageId") UUID imageId) {
        IngredientImageService.IngredientImage image = imageService.getImage(imageId);
        return ResponseEntity.ok().contentType(image.mediaType())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.resource());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @DeleteMapping("/remove/{ingredientId}")
    public void removeIngredient(
            @PathVariable("ingredientId") Long ingredientId
    ) {
        log.info("Called 'remove ingredient");
        service.removeIngredient(ingredientId);
    }
}
