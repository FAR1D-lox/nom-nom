package com.nomnom.search_service.service.impl;

import com.nomnom.UnitOfAccount;
import com.nomnom.search_service.exception.InvalidIngredientQuantityException;
import com.nomnom.search_service.service.QuantityNormalizer;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class QuantityNormalizerImpl implements QuantityNormalizer {

    @Override
    public long normalize(Long ingredientId, BigDecimal quantity, UnitOfAccount unit) {
        if (ingredientId == null || ingredientId <= 0 ||
                quantity == null || quantity.signum() <= 0 || unit == null)
            throw new InvalidIngredientQuantityException("Invalid ingredient quantity");

        long multiplier = switch (unit) {
            case GRAM -> 1_000L;
            case LITER -> 1_000_000L;
            case GLASSES -> 250_000L;
            case TEASPOONS -> 5_000L;
        };

        try {
            return quantity.multiply(BigDecimal.valueOf(multiplier)).longValueExact();
        } catch (ArithmeticException exception) {
            throw new InvalidIngredientQuantityException("Ingredient quantity is out of range or too precise");
        }
    }
}
