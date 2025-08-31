package com.tcrx.credits.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TigerBeetleLedgerTest {

    @Mock
    private JdbcCreditLedger jdbcCreditLedger;
    
    private TigerBeetleLedger tigerBeetleLedger;
    
    private final UUID userId = UUID.randomUUID();
    private final UUID jobId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        tigerBeetleLedger = new TigerBeetleLedger(jdbcCreditLedger);
    }

    @Test
    void balance_shouldDelegateToJdbcImplementation() {
        // Given
        when(jdbcCreditLedger.balance(userId)).thenReturn(100L);
        
        // When
        long balance = tigerBeetleLedger.balance(userId);
        
        // Then
        assertThat(balance).isEqualTo(100L);
        verify(jdbcCreditLedger).balance(userId);
    }

    @Test
    void grant_shouldDelegateToJdbcImplementation() {
        // When
        tigerBeetleLedger.grant(userId, 50L, "MANUAL_GRANT");
        
        // Then
        verify(jdbcCreditLedger).grant(userId, 50L, "MANUAL_GRANT");
    }

    @Test
    void debitIfSufficient_shouldDelegateToJdbcImplementation() {
        // Given
        when(jdbcCreditLedger.debitIfSufficient(userId, 30L, "JOB_SUCCESS_DEBIT", jobId))
            .thenReturn(true);
        
        // When
        boolean result = tigerBeetleLedger.debitIfSufficient(userId, 30L, "JOB_SUCCESS_DEBIT", jobId);
        
        // Then
        assertThat(result).isTrue();
        verify(jdbcCreditLedger).debitIfSufficient(userId, 30L, "JOB_SUCCESS_DEBIT", jobId);
    }
}
