package com.tcrx.credits.api;

import java.util.UUID;

/**
 * Public API for credit operations.
 * This is the exposed interface for other modules to use credit services.
 */
public interface CreditService {
    
    /**
     * Check if user has sufficient balance for an operation.
     * @param userId The user ID
     * @param amount The amount to check
     * @return true if user has sufficient balance
     */
    boolean hasValidBalance(UUID userId, int amount);
    
    /**
     * Debit credits from user account.
     * @param userId The user ID
     * @param amount The amount to debit
     * @param reason The reason for the debit
     * @param jobId Optional job ID associated with the debit
     * @throws InsufficientCreditsException if user doesn't have enough credits
     */
    void debitCredits(UUID userId, int amount, String reason, UUID jobId);
    
    /**
     * Grant credits to user account.
     * @param userId The user ID
     * @param amount The amount to grant
     * @param reason The reason for the grant
     * @param jobId Optional job ID associated with the grant
     */
    void grantCredits(UUID userId, int amount, String reason, UUID jobId);
    
    /**
     * Get current credit balance for user.
     * @param userId The user ID
     * @return Current balance
     */
    int getBalance(UUID userId);
}
