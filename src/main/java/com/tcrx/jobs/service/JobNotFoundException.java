package com.tcrx.jobs.service;

/**
 * Exception thrown when a requested job is not found.
 */
public class JobNotFoundException extends RuntimeException {
    
    public JobNotFoundException(String message) {
        super(message);
    }
    
    public JobNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
