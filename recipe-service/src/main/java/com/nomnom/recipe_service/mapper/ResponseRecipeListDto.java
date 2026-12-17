package com.nomnom.recipe_service.mapper;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nomnom.recipe_service.enums.RecipeStatus;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseRecipeListDto(
        Long id,
        String title,
        Instant createdAt,
        String previewUrl,
        RecipeStatus status
) {
}
