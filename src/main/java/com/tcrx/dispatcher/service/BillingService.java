package com.tcrx.dispatcher.service;

import java.util.UUID;

/**
 * Service for handling billing operations on job success.
 * This will be expanded in the billing module in a later phase.
 */
public interface BillingService {
    
    /**
     * Attempts to bill a user for a successful job.
     * This method should be called after a job succeeds.
     * 
     * @param userId the user ID
     * @param jobId the job ID
     * @param amount the amount to bill
     * @return true if billing was successful, false if failed (e.g., insufficient credits)
     */
    boolean billForSuccess(UUID userId, UUID jobId, int amount);
}
