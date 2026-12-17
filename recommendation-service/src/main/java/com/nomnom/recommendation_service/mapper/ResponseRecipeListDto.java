package com.nomnom.recommendation_service.mapper;

import java.time.Instant;

public record ResponseRecipeListDto(
        Long id,
        Long creatorId,
        String title,
        String previewUrl,
        Instant createdAt
) {
}
