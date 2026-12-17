package com.nomnom.search_service.mapper;

import java.time.Instant;

public record ResponseSearchIngredientDto(
        Long id,
        Instant createdAt,
        Instant updatedAt,
        String title,
        String description,
        String previewUrl
) {
}
