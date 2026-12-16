package com.nomnom.search_service.mapper;

import com.nomnom.UnitOfAccount;

import java.math.BigDecimal;

public record ResponseSearchRecipeIngredientDto(
        Long ingredientId,
        String name,
        BigDecimal quantity,
        UnitOfAccount unitOfAccount
) {
}
