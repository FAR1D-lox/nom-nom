package com.nomnom.recipe_service.mapper;

import com.nomnom.recipe_service.enums.DietType;
import com.nomnom.recipe_service.enums.DishTaste;
import com.nomnom.recipe_service.enums.DishType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

public record RequestRecipeEditDto(
        String title,
        String description,
        Set<@NotNull DietType> dietTypes,
        @Size(min = 1) Set<@NotNull DishTaste> dishTastes,
        @Size(min = 1) Set<@NotNull DishType> dishTypes,
        String videoUrl,
        String previewUrl,
        @Size(min = 1) List<@NotNull @Valid RecipeIngredientDto> ingredients
) {
}
