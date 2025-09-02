package com.tcrx.infrastructure.api;

import java.time.Duration;

/**
 * Public API for metrics operations.
 * This is the exposed interface for other modules to use metrics services.
 */
public interface MetricsCollector {
    
    // Job metrics
    void incrementQueueDepth();
    void decrementQueueDepth();

    void recordJobTimeToSuccess(java.time.Duration duration);
    
    void recordJobSucceeded();
    
    void incrementActiveJobs();
    void decrementActiveJobs();
    void recordJobFailed();

    // Attempt metrics
    void recordAttemptStarted();
    void recordAttemptSuccess(Duration duration);
    void recordAttemptFailure(Duration duration);
}
