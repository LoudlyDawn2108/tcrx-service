package com.tcrx.credits.controller;

import com.tcrx.auth.api.AuthenticationException;
import com.tcrx.auth.api.AuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;
import com.tcrx.credits.api.CreditService;
import java.util.Map;

/**
 * REST controller for credit-related operations
 */
@RestController
@RequestMapping("/api/credits")
public class CreditsController {
    
    private final CreditService creditService;
    private final AuthenticationService authenticationService;
    
    public CreditsController(CreditService creditService, AuthenticationService authenticationService) {
        this.creditService = creditService;
        this.authenticationService = authenticationService;
    }
    
    /**
     * Get current credit balance for authenticated user
     * @param request HTTP request for JWT extraction
     * @return Current credit balance
     */
    @GetMapping("/balance")
    public ResponseEntity<Map<String, Integer>> getBalance(HttpServletRequest request) {
        UUID userId = getUserIdFromRequest(request);
        int balance = creditService.getBalance(userId);
        return ResponseEntity.ok(Map.of("balance", balance));
    }
    
    private UUID getUserIdFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        try {
            return authenticationService.extractUserFromAuthHeader(authHeader);
        } catch (AuthenticationException e) {
            throw e; // Let the global exception handler deal with it
        }
    }
}
