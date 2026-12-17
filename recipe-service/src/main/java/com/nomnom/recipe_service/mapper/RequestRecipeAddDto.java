package com.nomnom.recipe_service.mapper;

import com.nomnom.recipe_service.enums.DietType;
import com.nomnom.recipe_service.enums.DishTaste;
import com.nomnom.recipe_service.enums.DishType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Set;

public record RequestRecipeAddDto(
        @NotBlank String title,
        @NotBlank String description,
        Set<@NotNull DietType> dietTypes,
        @NotEmpty Set<@NotNull DishTaste> dishTastes,
        @NotEmpty Set<@NotNull DishType> dishTypes,
        String videoUrl,
        String previewUrl,
        @NotEmpty List<@NotNull @Valid RecipeIngredientDto> ingredients
)
{ }
