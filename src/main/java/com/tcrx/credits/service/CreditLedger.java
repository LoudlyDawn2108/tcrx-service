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
}
