package com.tcrx.credits.service;

import com.tcrx.domain.repository.CreditLedgerRepository;
import com.tcrx.domain.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CreditsQueryService {
    
    private final CreditLedgerRepository creditLedgerRepository;
    private final UserRepository userRepository;
    
    public CreditsQueryService(CreditLedgerRepository creditLedgerRepository, 
                              UserRepository userRepository) {
        this.creditLedgerRepository = creditLedgerRepository;
        this.userRepository = userRepository;
    }
    
    /**
     * Gets current credit balance for a user using cached value for performance
     */
    public int getCurrentBalance(UUID userId) {
        return userRepository.findById(userId)
                .map(user -> user.creditsCached())
                .orElse(0);
    }
    
    /**
     * Calculates actual balance from ledger (used for verification/reconciliation)
     */
    public int calculateActualBalance(UUID userId) {
        return creditLedgerRepository.calculateCurrentBalance(userId);
    }
    
    /**
     * Checks if user has sufficient credits for a transaction
     */
    public boolean hasSufficientCredits(UUID userId, int requiredCredits) {
        return getCurrentBalance(userId) >= requiredCredits;
    }
}
