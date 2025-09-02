package com.tcrx.credits.controller;

import com.tcrx.auth.api.AuthenticationService;
import com.tcrx.credits.api.CreditService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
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
    private CreditService creditService;
    
    @Mock
    private AuthenticationService authenticationService;
    
    @Mock
    private HttpServletRequest httpServletRequest;

    @InjectMocks
    private CreditsController creditsController;
    
    private UUID userId;
    
    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
    }

    @Test
    void getBalance_shouldReturnUserBalance() {
        // Given
        String authHeader = "Bearer valid-jwt-token";
        when(httpServletRequest.getHeader("Authorization")).thenReturn(authHeader);
        when(authenticationService.extractUserFromAuthHeader(authHeader)).thenReturn(userId);
        when(creditService.getBalance(userId)).thenReturn(150);
        
        // When
        ResponseEntity<Map<String, Integer>> response = creditsController.getBalance(httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("balance", 150);
    }

    @Test
    void getBalance_shouldReturnZeroForNewUser() {
        // Given
        String authHeader = "Bearer valid-jwt-token";
        when(httpServletRequest.getHeader("Authorization")).thenReturn(authHeader);
        when(authenticationService.extractUserFromAuthHeader(authHeader)).thenReturn(userId);
        when(creditService.getBalance(userId)).thenReturn(0);
        
        // When
        ResponseEntity<Map<String, Integer>> response = creditsController.getBalance(httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("balance", 0);
    }
}
