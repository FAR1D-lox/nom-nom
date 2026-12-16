package com.nomnom.recipe_service.mapper;

import com.nomnom.UnitOfAccount;

public record RecipeIngredientDto(
        Long ingredientId,
        Double quantity,
        UnitOfAccount unitOfAccount
) { }
