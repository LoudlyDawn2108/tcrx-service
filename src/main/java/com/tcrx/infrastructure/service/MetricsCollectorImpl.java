package com.tcrx.infrastructure.service;

import com.tcrx.infrastructure.api.MetricsCollector;
import com.tcrx.infrastructure.metrics.MetricsService;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Implementation of the public MetricsCollector API.
 * This facade delegates to internal metrics services while maintaining module boundaries.
 */
@Service
public class MetricsCollectorImpl implements MetricsCollector {
    
    private final MetricsService metricsService;
    
    public MetricsCollectorImpl(MetricsService metricsService) {
        this.metricsService = metricsService;
    }
    
    @Override
    public void incrementQueueDepth() {
        metricsService.incrementQueueDepth();
    }
    
    @Override
    public void decrementQueueDepth() {
        metricsService.decrementQueueDepth();
    }
    
    @Override
    public void recordAttemptStarted() {
        metricsService.recordAttemptStarted();
    }
    
    @Override
    public void recordAttemptSuccess(java.time.Duration duration) {
        metricsService.recordAttemptSuccess(duration);
    }
    
    @Override
    public void recordAttemptFailure(java.time.Duration duration) {
        metricsService.recordAttemptFailure(duration);
    }
    
    @Override
    public void recordJobTimeToSuccess(java.time.Duration duration) {
        metricsService.recordJobTimeToSuccess(duration);
    }
    
    @Override
    public void recordJobSucceeded() {
        metricsService.recordJobSucceeded();
    }
    
    @Override
    public void recordJobFailed() {
        metricsService.recordJobFailed();
    }
    
    @Override
    public void incrementActiveJobs() {
        metricsService.incrementActiveJobs();
    }
    
    @Override
    public void decrementActiveJobs() {
        metricsService.decrementActiveJobs();
    }
}
