package com.tcrx.credits.controller;

import com.tcrx.auth.service.AuthenticationRequiredException;
import com.tcrx.auth.service.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;
import com.tcrx.credits.service.CreditLedger;
import java.util.Map;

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
            try {
                return jwtService.parseToken(token).userId();
            } catch (Exception e) {
                throw new AuthenticationRequiredException("Invalid JWT token");
            }
        }
        throw new AuthenticationRequiredException("No valid JWT token found");
    }
}
