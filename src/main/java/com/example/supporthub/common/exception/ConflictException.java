package com.example.supporthub.common.exception;

/**
 * Exception for conflict/duplicate resources (409).
 */
public class ConflictException extends RuntimeException {
    
    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
