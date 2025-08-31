package com.tcrx.credits.service;

import com.tcrx.domain.model.CreditLedgerEntry;
import com.tcrx.domain.model.User;
import com.tcrx.domain.repository.CreditLedgerRepository;
import com.tcrx.domain.repository.UserRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * JDBC-based implementation of CreditLedger using database transactions
 * for atomic credit operations.
 */
@Service
@ConditionalOnProperty(name = "credits.engine", havingValue = "jdbc", matchIfMissing = true)
public class JdbcCreditLedger implements CreditLedger {
    
    private final UserRepository userRepository;
    private final CreditLedgerRepository creditLedgerRepository;
    
    public JdbcCreditLedger(UserRepository userRepository, 
                           CreditLedgerRepository creditLedgerRepository) {
        this.userRepository = userRepository;
        this.creditLedgerRepository = creditLedgerRepository;
    }
    
    @Override
    @Transactional(readOnly = true)
    public long balance(UUID userId) {
        return userRepository.findById(userId)
                .map(user -> (long) user.creditsCached())
                .orElse(0L);
    }
    
    @Override
    @Transactional
    public void grant(UUID userId, long amount, String reason) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        
        // Lock user row for update and get current balance
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        
        // Create ledger entry
        CreditLedgerEntry entry = CreditLedgerEntry.create(
                userId,
                (int) amount,
                mapStringToReason(reason),
                null
        );
        creditLedgerRepository.save(entry);
        
        // Update cached balance using direct update
        int newBalance = user.creditsCached() + (int) amount;
        userRepository.updateCredits(userId, newBalance);
    }
    
    @Override
    @Transactional
    public boolean debitIfSufficient(UUID userId, long amount, String reason, UUID jobId) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        
        // Lock user row for update and get current balance
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        
        // Check if sufficient balance
        if (user.creditsCached() < amount) {
            return false;
        }
        
        // Create debit ledger entry
        CreditLedgerEntry entry = CreditLedgerEntry.create(
                userId,
                -(int) amount, // negative for debit
                mapStringToReason(reason),
                jobId
        );
        creditLedgerRepository.save(entry);
        
        // Update cached balance using direct update
        int newBalance = user.creditsCached() - (int) amount;
        userRepository.updateCredits(userId, newBalance);
        
        return true;
    }
    
    private CreditLedgerEntry.CreditReason mapStringToReason(String reason) {
        try {
            return CreditLedgerEntry.CreditReason.valueOf(reason.toUpperCase());
        } catch (IllegalArgumentException e) {
            // Default to ADMIN_ADJUSTMENT for unknown reasons
            return CreditLedgerEntry.CreditReason.ADMIN_ADJUSTMENT;
        }
    }
}
