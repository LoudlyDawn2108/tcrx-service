package com.tcrx.dispatcher.service;

import com.tcrx.credits.service.CreditLedger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Implementation of BillingService using the credit ledger.
 */
public class CreditLedgerBillingService implements BillingService {
    
    private static final Logger logger = LoggerFactory.getLogger(CreditLedgerBillingService.class);
    
    private final CreditLedger creditLedger;
    
    public CreditLedgerBillingService(CreditLedger creditLedger) {
        this.creditLedger = creditLedger;
    }
    
    @Override
    public boolean billForSuccess(UUID userId, UUID jobId, int amount) {
        try {
            boolean success = creditLedger.debitIfSufficient(userId, amount, "Job success billing", jobId);
            if (success) {
                logger.info("Successfully billed user {} for job {} amount {}", userId, jobId, amount);
            } else {
                logger.warn("Failed to bill user {} for job {} amount {} - insufficient credits", 
                           userId, jobId, amount);
            }
            return success;
        } catch (Exception e) {
            logger.error("Error billing user {} for job {} amount {}", userId, jobId, amount, e);
            return false;
        }
    }
}
