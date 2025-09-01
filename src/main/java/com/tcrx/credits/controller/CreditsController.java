package com.tcrx.credits.controller;

import com.tcrx.auth.service.JwtService;
import com.tcrx.credits.service.CreditLedger;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * REST controller for credit-related operations
 */
@RestController
@RequestMapping("/api/credits")
public class CreditsController {
    
    private final CreditLedger creditLedger;
    private final JwtService jwtService;
    
    public CreditsController(CreditLedger creditLedger, JwtService jwtService) {
        this.creditLedger = creditLedger;
        this.jwtService = jwtService;
    }
    
    /**
     * Get current credit balance for authenticated user
     * @param request HTTP request for JWT extraction
     * @return Current credit balance
     */
    @GetMapping("/balance")
    public ResponseEntity<Map<String, Long>> getBalance(HttpServletRequest request) {
        UUID userId = getUserIdFromRequest(request);
        long balance = creditLedger.balance(userId);
        return ResponseEntity.ok(Map.of("balance", balance));
    }
    
    private UUID getUserIdFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            return jwtService.parseToken(token).userId();
        }
        throw new RuntimeException("No valid JWT token found");
    }
}
