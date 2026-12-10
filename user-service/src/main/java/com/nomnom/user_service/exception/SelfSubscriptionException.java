package com.nomnom.user_service.exception;

public class SelfSubscriptionException extends IllegalArgumentException {

    public SelfSubscriptionException(String message) {
        super(message);
    }
}
