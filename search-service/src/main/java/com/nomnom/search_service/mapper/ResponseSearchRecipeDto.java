package com.nomnom.search_service.mapper;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

public record ResponseSearchRecipeDto(
    Long recipeId,
    String title,
    String previewUrl,
    List<ResponseSearchRecipeIngredientDto> ingredients,
    @JsonInclude(JsonInclude.Include.NON_NULL) Boolean banned
) {
    public ResponseSearchRecipeDto(Long recipeId, String title, String previewUrl,
                                   List<ResponseSearchRecipeIngredientDto> ingredients) {
        this(recipeId, title, previewUrl, ingredients, null);
    }
}
