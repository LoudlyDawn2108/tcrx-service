package com.tcrx.credits.controller;

import com.tcrx.auth.service.JwtService;
import com.tcrx.credits.service.CreditLedger;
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
    private CreditLedger creditLedger;
    
    @Mock
    private JwtService jwtService;
    
    @Mock
    private HttpServletRequest httpServletRequest;

    @InjectMocks
    private CreditsController creditsController;
    
    private UUID userId;
    private JwtService.JwtPrincipal jwtPrincipal;
    
    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        jwtPrincipal = new JwtService.JwtPrincipal(userId, "testuser");
    }

    @Test
    void getBalance_shouldReturnUserBalance() {
        // Given
        String authHeader = "Bearer valid-jwt-token";
        when(httpServletRequest.getHeader("Authorization")).thenReturn(authHeader);
        when(jwtService.parseToken("valid-jwt-token")).thenReturn(jwtPrincipal);
        when(creditLedger.balance(userId)).thenReturn(150L);
        
        // When
        ResponseEntity<Map<String, Long>> response = creditsController.getBalance(httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("balance", 150L);
    }

    @Test
    void getBalance_shouldReturnZeroForNewUser() {
        // Given
        String authHeader = "Bearer valid-jwt-token";
        when(httpServletRequest.getHeader("Authorization")).thenReturn(authHeader);
        when(jwtService.parseToken("valid-jwt-token")).thenReturn(jwtPrincipal);
        when(creditLedger.balance(userId)).thenReturn(0L);
        
        // When
        ResponseEntity<Map<String, Long>> response = creditsController.getBalance(httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("balance", 0L);
    }
}
