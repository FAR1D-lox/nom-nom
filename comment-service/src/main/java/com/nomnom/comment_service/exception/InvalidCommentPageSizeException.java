package com.nomnom.comment_service.exception;

public class InvalidCommentPageSizeException extends RuntimeException {

    public InvalidCommentPageSizeException(String message) {
        super(message);
    }
}
