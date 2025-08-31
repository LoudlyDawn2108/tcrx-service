package com.tcrx.credits.controller;

import com.tcrx.credits.service.CreditLedger;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    
    public CreditsController(CreditLedger creditLedger) {
        this.creditLedger = creditLedger;
    }
    
    /**
     * Get current credit balance for authenticated user
     */
    @GetMapping("/balance")
    public ResponseEntity<Map<String, Long>> getBalance(@AuthenticationPrincipal UUID userId) {
        long balance = creditLedger.balance(userId);
        return ResponseEntity.ok(Map.of("balance", balance));
    }
}
