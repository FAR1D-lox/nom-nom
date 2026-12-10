package com.nomnom.ingredient_service.exception;

import jakarta.persistence.EntityNotFoundException;

public class IngredientNotFoundException extends EntityNotFoundException {

    public IngredientNotFoundException(String message) {
        super(message);
    }
}
