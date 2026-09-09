package com.nomnom.recipe_service.exception;

public class EntityEmptyException extends RuntimeException {
    public EntityEmptyException(String message) {
        super(message);
    }
}
