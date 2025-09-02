package com.tcrx.credits.service;

import com.tcrx.credits.api.CreditService;
import com.tcrx.credits.api.InsufficientCreditsException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Implementation of the public CreditService API.
 * This facade delegates to internal credit services while maintaining module boundaries.
 */
@Service
public class CreditServiceImpl implements CreditService {
    
    private final CreditLedger creditLedger;
    
    public CreditServiceImpl(CreditLedger creditLedger) {
        this.creditLedger = creditLedger;
    }
    
    @Override
    public boolean hasValidBalance(UUID userId, int amount) {
        long currentBalance = creditLedger.balance(userId);
        return currentBalance >= amount;
    }
    
    @Override
    public void debitCredits(UUID userId, int amount, String reason, UUID jobId) {
        long currentBalance = creditLedger.balance(userId);
        if (currentBalance < amount) {
            throw new InsufficientCreditsException(amount, (int) currentBalance);
        }
        creditLedger.debit(userId, amount, reason, jobId);
    }
    
    @Override
    public void grantCredits(UUID userId, int amount, String reason, UUID jobId) {
        creditLedger.grant(userId, amount, reason);
    }
    
    @Override
    public int getBalance(UUID userId) {
        return (int) creditLedger.balance(userId);
    }
}
