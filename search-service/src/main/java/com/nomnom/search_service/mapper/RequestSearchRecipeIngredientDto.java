package com.nomnom.search_service.mapper;

import com.nomnom.UnitOfAccount;

import java.math.BigDecimal;

public record RequestSearchRecipeIngredientDto(
    Long ingredientId,
    BigDecimal quantity,
    UnitOfAccount unitOfAccount
) {
}
