package com.tcrx.recovery.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for recovery operations.
 */
@ConfigurationProperties(prefix = "recovery")
public record RecoveryProperties(
    /**
     * How long after last_attempt_at a job is considered stale
     */
    long staleJobThresholdMs,
    
    /**
     * Whether to enable the admin recovery endpoint
     */
    boolean adminEndpointEnabled,
    
    /**
     * Maximum number of jobs to recover in a single batch
     */
    int maxRecoveryBatchSize
) {
    public RecoveryProperties() {
        this(60000L, false, 1000); // 1 minute threshold, admin disabled, max 1000 jobs
    }
}
