package com.nomnom.search_service.exception;

public class InvalidIngredientQuantityException extends RuntimeException {
    public InvalidIngredientQuantityException(String message) {
        super(message);
    }
}
