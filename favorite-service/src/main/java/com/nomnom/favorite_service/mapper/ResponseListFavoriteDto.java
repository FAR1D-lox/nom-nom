package com.nomnom.favorite_service.mapper;

public record ResponseListFavoriteDto(
        Long recipeId,
        String recipeTitle,
        String previewUrl
) {
}
