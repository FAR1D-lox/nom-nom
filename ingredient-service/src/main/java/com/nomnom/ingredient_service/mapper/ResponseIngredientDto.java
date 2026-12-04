package com.nomnom.ingredient_service.mapper;

import java.time.Instant;

public record ResponseIngredientDto(
        Long id,
        Instant createdAt,
        Instant updatedAt,
        String title,
        String description,
        String previewUrl
) {
}
