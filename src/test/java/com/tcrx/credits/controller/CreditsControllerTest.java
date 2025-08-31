package com.tcrx.credits.controller;

import com.tcrx.credits.service.CreditLedger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditsControllerTest {

    @Mock
    private CreditLedger creditLedger;

    @InjectMocks
    private CreditsController creditsController;

    @Test
    void getBalance_shouldReturnUserBalance() {
        // Given
        UUID userId = UUID.randomUUID();
        when(creditLedger.balance(userId)).thenReturn(150L);
        
        // When
        ResponseEntity<Map<String, Long>> response = creditsController.getBalance(userId);
        
        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("balance", 150L);
    }

    @Test
    void getBalance_shouldReturnZeroForNewUser() {
        // Given
        UUID userId = UUID.randomUUID();
        when(creditLedger.balance(userId)).thenReturn(0L);
        
        // When
        ResponseEntity<Map<String, Long>> response = creditsController.getBalance(userId);
        
        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("balance", 0L);
    }
}
