package com.tcrx.auth.api;

/**
 * Exception thrown when authentication fails or is required.
 * This is the public exception that other modules should catch.
 */
public class AuthenticationException extends RuntimeException {
    
    public AuthenticationException(String message) {
        super(message);
    }
    
    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
