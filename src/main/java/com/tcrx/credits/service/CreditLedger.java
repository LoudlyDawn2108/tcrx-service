package com.tcrx.credits.service;

import java.util.UUID;

/**
 * Credit ledger abstraction for managing user credit balances.
 * Provides atomic operations for granting and debiting credits.
 */
public interface CreditLedger {
    
    /**
     * Get current credit balance for a user
     * @param userId the user ID
     * @return current credit balance
     */
    long balance(UUID userId);
    
    /**
     * Grant credits to a user
     * @param userId the user ID
     * @param amount the amount to grant (must be positive)
     * @param reason the reason for granting credits
     */
    void grant(UUID userId, long amount, String reason);
    
    /**
     * Atomically debit credits from a user if sufficient balance exists
     * @param userId the user ID
     * @param amount the amount to debit (must be positive)
     * @param reason the reason for debiting credits
     * @param jobId optional job ID associated with the debit
     * @return true if debit was successful, false if insufficient balance
     */
    boolean debitIfSufficient(UUID userId, long amount, String reason, UUID jobId);
    
    /**
     * Credit credits to a user (alias for grant for backward compatibility)
     * @param userId the user ID
     * @param amount the amount to credit
     * @param reason the reason for crediting
     */
    default void credit(UUID userId, long amount, String reason) {
        grant(userId, amount, reason);
    }
    
    /**
     * Debit credits from a user (non-atomic version for testing/admin)
     * @param userId the user ID
     * @param amount the amount to debit
     * @param reason the reason for debiting
     * @param jobId optional job ID associated with the debit
     */
    default void debit(UUID userId, long amount, String reason, UUID jobId) {
        if (!debitIfSufficient(userId, amount, reason, jobId)) {
            throw new InsufficientCreditsException("Insufficient credits for user: " + userId);
        }
    }
    
    /**
     * Exception thrown when attempting to debit more credits than available
     */
    class InsufficientCreditsException extends RuntimeException {
        public InsufficientCreditsException(String message) {
            super(message);
        }
    }
}
