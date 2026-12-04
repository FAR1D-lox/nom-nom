package com.nomnom.recipe_service.mapper;

import com.nomnom.recipe_service.enums.UnitOfAccount;

public record ResponseRecipeIngredientDto(
        Long ingredientId,
        String name,
        Double quantity,
        UnitOfAccount unitOfAccount
) {
}
