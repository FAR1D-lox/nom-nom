package com.nomnom.recipe_service.mapper;

import com.nomnom.recipe_service.enums.DietType;
import com.nomnom.recipe_service.enums.DishTaste;
import com.nomnom.recipe_service.enums.DishType;

import java.util.List;
import java.util.Set;

public record RequestRecipeEditDto(
        String title,
        String description,
        Set<DietType> dietTypes,
        Set<DishTaste> dishTastes,
        Set<DishType> dishTypes,
        String videoUrl,
        String previewUrl,
        List<RecipeIngredientDto> ingredients
) {
}
