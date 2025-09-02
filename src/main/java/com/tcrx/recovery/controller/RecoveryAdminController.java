package com.tcrx.recovery.controller;

import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.recovery.config.RecoveryProperties;
import com.tcrx.recovery.service.RecoveryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Admin controller for recovery operations.
 * Only enabled when recovery.adminEndpointEnabled=true.
 */
@RestController
@RequestMapping("/api/admin/recovery")
@ConditionalOnProperty(name = "recovery.adminEndpointEnabled", havingValue = "true")
public class RecoveryAdminController {
    
    private final RecoveryService recoveryService;
    
    public RecoveryAdminController(RecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }
    
    /**
     * Preview stale IN_PROGRESS jobs that would be recovered.
     */
    @GetMapping("/preview")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> previewRecovery() {
        List<RegistrationJob> staleJobs = recoveryService.getStaleJobs();
        long purgeCount = recoveryService.previewPurgeCount();
        
        return ResponseEntity.ok(Map.of(
            "staleJobs", staleJobs,
            "staleJobCount", staleJobs.size(),
            "purgeableAttempts", purgeCount
        ));
    }
}
