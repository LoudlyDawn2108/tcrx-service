package com.tcrx.credits.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Placeholder TigerBeetle implementation that delegates to JDBC implementation
 * until real TigerBeetle integration is implemented in a future phase.
 */
@Service
@ConditionalOnProperty(name = "credits.engine", havingValue = "tigerbeetle")
public class TigerBeetleLedger implements CreditLedger {
    
    private final JdbcCreditLedger delegate;
    
    public TigerBeetleLedger(JdbcCreditLedger delegate) {
        this.delegate = delegate;
    }
    
    @Override
    public long balance(UUID userId) {
        // TODO: Replace with actual TigerBeetle implementation
        return delegate.balance(userId);
    }
    
    @Override
    public void grant(UUID userId, long amount, String reason) {
        // TODO: Replace with actual TigerBeetle implementation
        delegate.grant(userId, amount, reason);
    }
    
    @Override
    public boolean debitIfSufficient(UUID userId, long amount, String reason, UUID jobId) {
        // TODO: Replace with actual TigerBeetle implementation
        return delegate.debitIfSufficient(userId, amount, reason, jobId);
    }
}
