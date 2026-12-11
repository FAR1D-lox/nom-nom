package com.nomnom.complaint_service.exception;

public class InvalidComplaintException extends RuntimeException {

    public InvalidComplaintException(String message) {
        super(message);
    }
}
