package com.tcrx.credits.api;

/**
 * Exception thrown when user doesn't have sufficient credits.
 */
public class InsufficientCreditsException extends RuntimeException {
    
    private final int required;
    private final int available;
    
    public InsufficientCreditsException(int required, int available) {
        super(String.format("Insufficient credits: required %d, available %d", required, available));
        this.required = required;
        this.available = available;
    }
    
    public int getRequired() {
        return required;
    }
    
    public int getAvailable() {
        return available;
    }
}
