package com.nomnom.authorization_service.exception;

public class InvalidRecoveryCodeException extends RuntimeException {
    public InvalidRecoveryCodeException() {
        super("Invalid or expired recovery code");
    }
}
