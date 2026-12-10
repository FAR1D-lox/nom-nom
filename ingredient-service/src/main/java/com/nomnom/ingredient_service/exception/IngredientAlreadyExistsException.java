package com.nomnom.ingredient_service.exception;

import jakarta.persistence.EntityExistsException;

public class IngredientAlreadyExistsException extends EntityExistsException {

    public IngredientAlreadyExistsException(String message) {
        super(message);
    }
}
