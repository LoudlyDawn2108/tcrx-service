package com.tcrx.auth.service;

/**
 * Exception thrown when authentication is required but not provided or invalid.
 */
public class AuthenticationRequiredException extends RuntimeException {
    
    public AuthenticationRequiredException(String message) {
        super(message);
    }
    
    public AuthenticationRequiredException(String message, Throwable cause) {
        super(message, cause);
    }
}
