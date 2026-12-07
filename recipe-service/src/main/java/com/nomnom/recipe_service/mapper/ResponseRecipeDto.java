package com.nomnom.recipe_service.mapper;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nomnom.recipe_service.enums.DietType;
import com.nomnom.recipe_service.enums.DishTaste;
import com.nomnom.recipe_service.enums.DishType;
import com.nomnom.recipe_service.enums.RecipeStatus;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseRecipeDto(
        Long id,
        String title,
        String description,
        Instant createdAt,
        Instant updatedAt,
        Long creatorId,
        Long likesCount,
        Long dislikesCount,
        Long viewsCount,
        Long commentsCount,
        Set<DietType> dietTypes,
        Set<DishTaste> dishTastes,
        Set<DishType> dishTypes,
        RecipeStatus status,
        String videoUrl,
        String previewUrl,
        List<ResponseRecipeIngredientDto> ingredients
)
{ }
