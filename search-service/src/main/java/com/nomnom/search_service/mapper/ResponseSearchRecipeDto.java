package com.nomnom.search_service.mapper;

import java.util.List;

public record ResponseSearchRecipeDto(
    Long recipeId,
    String title,
    String previewUrl,
    List<ResponseSearchRecipeIngredientDto> ingredients
) {
}
