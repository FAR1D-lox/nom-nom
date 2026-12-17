package com.nomnom.recipe_service.mapper;

import com.nomnom.UnitOfAccount;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RecipeIngredientDto(
        @NotNull @Positive Long ingredientId,
        @NotNull @Positive Double quantity,
        @NotNull UnitOfAccount unitOfAccount
) { }
