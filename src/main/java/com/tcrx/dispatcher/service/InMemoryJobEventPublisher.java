package com.tcrx.dispatcher.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * In-memory implementation of JobEventPublisher for testing and development.
 * Will be replaced with SSE-enabled implementation in Phase 09.
 */
public class InMemoryJobEventPublisher implements JobEventPublisher {
    
    private static final Logger logger = LoggerFactory.getLogger(InMemoryJobEventPublisher.class);
    
    @Override
    public void publishAttemptStarted(UUID jobId, UUID userId, int attemptNumber) {
        logger.info("Job attempt started: jobId={}, userId={}, attemptNumber={}", 
                   jobId, userId, attemptNumber);
    }
    
    @Override
    public void publishAttemptCompleted(UUID jobId, UUID userId, int attemptNumber, boolean success, String message) {
        logger.info("Job attempt completed: jobId={}, userId={}, attemptNumber={}, success={}, message={}", 
                   jobId, userId, attemptNumber, success, message);
    }
    
    @Override
    public void publishJobSucceeded(UUID jobId, UUID userId, int totalAttempts) {
        logger.info("Job succeeded: jobId={}, userId={}, totalAttempts={}", 
                   jobId, userId, totalAttempts);
    }
    
    @Override
    public void publishJobFailed(UUID jobId, UUID userId, int totalAttempts, String reason) {
        logger.info("Job failed: jobId={}, userId={}, totalAttempts={}, reason={}", 
                   jobId, userId, totalAttempts, reason);
    }
}
