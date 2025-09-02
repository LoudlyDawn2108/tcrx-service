package com.tcrx.jobs.service;

import com.tcrx.jobs.api.JobService;
import com.tcrx.jobs.model.JobStatus;
import com.tcrx.jobs.model.RegistrationJob;
import com.tcrx.jobs.model.RegistrationJobAttempt;
import com.tcrx.jobs.repository.RegistrationJobAttemptRepository;
import com.tcrx.jobs.repository.RegistrationJobRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Implementation of the public JobService API.
 * This facade provides controlled access to job operations while maintaining module boundaries.
 */
@Service
public class JobServiceImpl implements JobService {
    
    private final RegistrationJobRepository jobRepository;
    private final RegistrationJobAttemptRepository attemptRepository;
    
    public JobServiceImpl(RegistrationJobRepository jobRepository, 
                         RegistrationJobAttemptRepository attemptRepository) {
        this.jobRepository = jobRepository;
        this.attemptRepository = attemptRepository;
    }
    
    @Override
    public RegistrationJob findJobById(UUID jobId) {
        return jobRepository.findById(jobId).orElse(null);
    }
    
    @Override
    public List<RegistrationJob> findJobsByUserId(UUID userId, String status, int limit, int offset) {
        if (status != null) {
            JobStatus jobStatus = JobStatus.valueOf(status.toUpperCase());
            return jobRepository.findByUserIdAndStatusOrderByCreatedAtDesc(userId, jobStatus, limit);
        } else {
            return jobRepository.findByUserIdOrderByCreatedAtDesc(userId, limit);
        }
    }
    
    @Override
    public RegistrationJob saveJob(RegistrationJob job) {
        return jobRepository.save(job);
    }
    
    @Override
    public Optional<RegistrationJob> findJobByIdempotencyKey(String idempotencyKey) {
        return jobRepository.findByIdempotencyKey(idempotencyKey);
    }
    
    @Override
    public List<RegistrationJob> findJobsReadyForDispatch(Instant now, int limit) {
        return jobRepository.findByStatusAndStartAtBeforeOrderByStartAtAsc(JobStatus.READY, now);
    }
    
    @Override
    public List<RegistrationJob> findJobsToPromote(Instant now, int limit) {
        return jobRepository.selectPendingWithinHorizon(now);
    }
    
    @Override
    public List<RegistrationJob> findStaleInProgressJobs(Instant staleThreshold) {
        return jobRepository.findStaleInProgressJobs(staleThreshold);
    }
    
    @Override
    public List<RegistrationJobAttempt> findAttemptsByJobId(UUID jobId, boolean includeExpired) {
        return attemptRepository.findByJobIdOrderByAttemptNumberDesc(jobId);
    }
    
    @Override
    public RegistrationJobAttempt saveAttempt(RegistrationJobAttempt attempt) {
        return attemptRepository.save(attempt);
    }
    
    @Override
    public long getAttemptCount(UUID jobId) {
        return attemptRepository.countByJobId(jobId);
    }
    
    @Override
    public boolean transitionJobStatus(UUID jobId, JobStatus fromStatus, JobStatus toStatus, Instant now) {
        return jobRepository.transition(jobId, fromStatus, toStatus, now) > 0;
    }
    
    @Override
    public boolean markJobReady(UUID jobId, Instant now) {
        return jobRepository.markReady(jobId, now) > 0;
    }
    
    @Override
    public boolean markJobSucceeded(UUID jobId, Instant now) {
        return jobRepository.markSucceededIfNot(jobId, now) > 0;
    }
    
    @Override
    public boolean markJobFailed(UUID jobId, Instant now) {
        return jobRepository.markFailed(jobId, now) > 0;
    }
    
    @Override
    public boolean markJobBilled(UUID jobId, Instant now) {
        return jobRepository.markBilled(jobId, now) > 0;
    }
    
    @Override
    public RegistrationJobAttempt createAttempt(UUID jobId, int attemptNumber) {
        RegistrationJobAttempt attempt = RegistrationJobAttempt.start(jobId, attemptNumber);
        return attemptRepository.save(attempt);
    }
    
    @Override
    public void completeAttempt(Long attemptId, RegistrationJobAttempt.AttemptStatus status, Integer httpStatus, String errorCode, String message) {
        RegistrationJobAttempt attempt = attemptRepository.findById(attemptId).orElse(null);
        if (attempt != null) {
            RegistrationJobAttempt completed = attempt.complete(status, httpStatus, errorCode, message);
            attemptRepository.save(completed);
        }
    }
}
