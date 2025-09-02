package com.tcrx.jobs.api;

import com.tcrx.jobs.model.JobStatus;
import com.tcrx.jobs.model.RegistrationJob;
import com.tcrx.jobs.model.RegistrationJobAttempt;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public API for job operations.
 * This interface provides controlled access to job data and operations
 * without exposing internal repository implementations.
 */
public interface JobService {
    
    /**
     * Find a job by its ID.
     */
    RegistrationJob findJobById(UUID jobId);
    
    /**
     * Find jobs by user ID with optional filters.
     */
    List<RegistrationJob> findJobsByUserId(UUID userId, String status, int limit, int offset);
    
    /**
     * Save or update a job.
     */
    RegistrationJob saveJob(RegistrationJob job);
    
    /**
     * Check if a job exists with the given idempotency key.
     */
    Optional<RegistrationJob> findJobByIdempotencyKey(String idempotencyKey);
    
    /**
     * Find jobs that are ready for dispatch (status = READY and start_at <= now).
     */
    List<RegistrationJob> findJobsReadyForDispatch(Instant now, int limit);
    
    /**
     * Find jobs that should be promoted from PENDING to READY.
     */
    List<RegistrationJob> findJobsToPromote(Instant now, int limit);
    
    /**
     * Find stale IN_PROGRESS jobs for recovery.
     */
    List<RegistrationJob> findStaleInProgressJobs(Instant staleThreshold);
    
    /**
     * Find job attempts for a specific job.
     */
    List<RegistrationJobAttempt> findAttemptsByJobId(UUID jobId, boolean includeExpired);
    
    /**
     * Save a job attempt.
     */
    RegistrationJobAttempt saveAttempt(RegistrationJobAttempt attempt);
    
    /**
     * Get attempt count for a job.
     */
    long getAttemptCount(UUID jobId);
    
    /**
     * Transition job status atomically.
     */
    boolean transitionJobStatus(UUID jobId, JobStatus fromStatus, JobStatus toStatus, Instant now);
    
    /**
     * Mark a job as ready.
     */
    boolean markJobReady(UUID jobId, Instant now);
    
    /**
     * Mark a job as succeeded.
     */
    boolean markJobSucceeded(UUID jobId, Instant now);
    
    /**
     * Mark a job as failed.
     */
    boolean markJobFailed(UUID jobId, Instant now);
    
    /**
     * Mark a job as billed.
     */
    boolean markJobBilled(UUID jobId, Instant now);
    
    /**
     * Creates a new job attempt.
     */
    RegistrationJobAttempt createAttempt(UUID jobId, int attemptNumber);
    
    /**
     * Completes a job attempt with the given status and details.
     */
    void completeAttempt(Long attemptId, RegistrationJobAttempt.AttemptStatus status, Integer httpStatus, String errorCode, String message);
}
