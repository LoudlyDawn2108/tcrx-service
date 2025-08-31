package com.tcrx.scheduler.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the scheduler module.
 */
@ConfigurationProperties(prefix = "registration.scheduler")
public record SchedulerProperties(
    /**
     * How far into the future to look for PENDING jobs to promote to READY.
     * Jobs with start_at <= now() + horizon will be promoted.
     */
    int prefetchHorizonSeconds,
    
    /**
     * Clock skew tolerance for dispatch timing.
     * Jobs will be dispatched when current time >= start_at - tolerance.
     */
    long clockSkewToleranceMs,
    
    /**
     * Maximum number of jobs to process in each promotion cycle.
     */
    int maxJobsPerCycle
) {
    public SchedulerProperties {
        if (prefetchHorizonSeconds <= 0) {
            throw new IllegalArgumentException("prefetchHorizonSeconds must be positive");
        }
        if (clockSkewToleranceMs < 0) {
            throw new IllegalArgumentException("clockSkewToleranceMs cannot be negative");
        }
        if (maxJobsPerCycle <= 0) {
            maxJobsPerCycle = 500; // Default value
        }
    }
}
