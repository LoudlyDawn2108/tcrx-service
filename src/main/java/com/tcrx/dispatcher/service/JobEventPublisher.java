package com.tcrx.dispatcher.service;

import java.util.UUID;

/**
 * Event publisher for job state changes.
 * This interface will be connected to SSE in a later phase.
 */
public interface JobEventPublisher {
    
    /**
     * Publishes an event when a job attempt starts.
     * 
     * @param jobId the job ID
     * @param userId the user ID for filtering
     * @param attemptNumber the attempt number
     */
    void publishAttemptStarted(UUID jobId, UUID userId, int attemptNumber);
    
    /**
     * Publishes an event when a job attempt completes.
     * 
     * @param jobId the job ID
     * @param userId the user ID for filtering
     * @param attemptNumber the attempt number
     * @param success whether the attempt was successful
     * @param message optional message
     */
    void publishAttemptCompleted(UUID jobId, UUID userId, int attemptNumber, boolean success, String message);
    
    /**
     * Publishes an event when a job succeeds.
     * 
     * @param jobId the job ID
     * @param userId the user ID for filtering
     * @param totalAttempts the total number of attempts made
     */
    void publishJobSucceeded(UUID jobId, UUID userId, int totalAttempts);
    
    /**
     * Publishes an event when a job fails permanently.
     * 
     * @param jobId the job ID
     * @param userId the user ID for filtering
     * @param totalAttempts the total number of attempts made
     * @param reason the failure reason
     */
    void publishJobFailed(UUID jobId, UUID userId, int totalAttempts, String reason);
}
