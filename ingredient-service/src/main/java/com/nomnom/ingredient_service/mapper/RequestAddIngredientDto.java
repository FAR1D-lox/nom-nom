package com.nomnom.ingredient_service.mapper;

import jakarta.validation.constraints.NotBlank;

public record RequestAddIngredientDto(
        @NotBlank String title,
        @NotBlank String description,
        @NotBlank String previewUrl
) {
}
