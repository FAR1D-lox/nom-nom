package com.nomnom.search_service.service;

import com.nomnom.UnitOfAccount;

import java.math.BigDecimal;

public interface QuantityNormalizer {
    long normalize(
            Long ingredientId,
            BigDecimal quantity,
            UnitOfAccount unit);

    static String getIngredientKey(Long ingredientId, UnitOfAccount unit) {
        return ingredientId + (unit == UnitOfAccount.GRAM ? ":mass" : ":volume");
    }
}
