package com.nomnom.recipe_service.exception;

public class ResourceBannedException extends RuntimeException {
    public ResourceBannedException(String message) {
        super(message);
    }
}
