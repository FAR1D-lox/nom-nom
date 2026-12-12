package com.nomnom.favorite_service.exception;

public class RecipeServiceUnavailableException extends RuntimeException {

    public RecipeServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
