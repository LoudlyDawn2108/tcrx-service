package com.tcrx.jobs.service;

import com.tcrx.credits.config.PricingProperties;
import com.tcrx.credits.service.CreditLedger;
import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.infrastructure.metrics.MetricsService;
import com.tcrx.jobs.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class JobService {
    
    private static final Logger logger = LoggerFactory.getLogger(JobService.class);
    
    private final RegistrationJobRepository jobRepository;
    private final RegistrationJobAttemptRepository attemptRepository;
    private final CreditLedger creditLedger;
    private final PricingProperties pricingProperties;
    private final MetricsService metricsService;
    
    @Value("${registration.retry.maxAttempts:100}")
    private int defaultMaxAttempts;
    
    @Value("${registration.retry.maxDurationMs:30000}")
    private long defaultMaxDurationMs;
    
    public JobService(
        RegistrationJobRepository jobRepository,
        RegistrationJobAttemptRepository attemptRepository,
        CreditLedger creditLedger,
        PricingProperties pricingProperties,
        MetricsService metricsService
    ) {
        this.jobRepository = jobRepository;
        this.attemptRepository = attemptRepository;
        this.creditLedger = creditLedger;
        this.pricingProperties = pricingProperties;
        this.metricsService = metricsService;
    }
    
    @Transactional
    public JobSummary createJob(UUID userId, CreateJobRequest request) {
        logger.debug("Creating job for user {} with idempotency key: {}", userId, request.idempotencyKey());
        
        // Check for existing job with same idempotency key
        Optional<RegistrationJob> existingJob = jobRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existingJob.isPresent()) {
            logger.info("Found existing job with idempotency key: {}", request.idempotencyKey());
            return toJobSummary(existingJob.get(), getAttemptsCount(existingJob.get().id()));
        }
        
        // Check balance
        long balance = creditLedger.balance(userId);
        if (balance < pricingProperties.pricePerSuccess()) {
            throw new InsufficientCreditsException("Insufficient credits. Required: " + 
                pricingProperties.pricePerSuccess() + ", Available: " + balance);
        }
        
        // Determine defaults
        Instant startAt = request.startAt() != null ? request.startAt() : Instant.now();
        int maxAttempts = request.maxAttempts() != null ? request.maxAttempts() : defaultMaxAttempts;
        long maxDurationMs = request.maxDurationMs() != null ? request.maxDurationMs() : defaultMaxDurationMs;
        
        // Determine initial status
        JobStatus initialStatus = startAt.isAfter(Instant.now()) ? JobStatus.PENDING : JobStatus.READY;
        
        RegistrationJob job = RegistrationJob.create(
            userId,
            request.courseSubjectId(),
            request.periodId(),
            startAt,
            request.idempotencyKey(),
            maxAttempts,
            maxDurationMs
        ).withStatus(initialStatus);
        
        try {
            RegistrationJob savedJob = jobRepository.save(job);
            logger.info("Created job {} with status {} for user {}", savedJob.id(), savedJob.status(), userId);
            
            // Record metrics
            metricsService.recordJobSubmitted();
            if (savedJob.status() == JobStatus.READY) {
                metricsService.incrementQueueDepth();
            }
            
            return toJobSummary(savedJob, getAttemptsCount(savedJob.id()));
        } catch (DataIntegrityViolationException e) {
            // Race condition: another thread created job with same idempotency key
            logger.info("Race condition detected for idempotency key: {}, retrieving existing job", request.idempotencyKey());
            return jobRepository.findByIdempotencyKey(request.idempotencyKey())
                .map(retrievedJob -> toJobSummary(retrievedJob, getAttemptsCount(retrievedJob.id())))
                .orElseThrow(() -> new RuntimeException("Job creation failed"));
        }
    }
    
    @Transactional
    public BulkCreateJobResponse createJobs(UUID userId, BulkCreateJobRequest request) {
        logger.debug("Creating {} jobs for user {}", request.jobs().size(), userId);
        
        List<JobSummary> created = new ArrayList<>();
        List<JobSummary> existing = new ArrayList<>();
        
        for (CreateJobRequest jobRequest : request.jobs()) {
            try {
                // Check if job exists first
                Optional<RegistrationJob> existingJob = jobRepository.findByIdempotencyKey(jobRequest.idempotencyKey());
                if (existingJob.isPresent()) {
                    existing.add(toJobSummary(existingJob.get(), getAttemptsCount(existingJob.get().id())));
                } else {
                    JobSummary summary = createJob(userId, jobRequest);
                    created.add(summary);
                }
            } catch (InsufficientCreditsException e) {
                logger.warn("Insufficient credits for job with idempotency key: {}", jobRequest.idempotencyKey());
                throw e; // Fail fast on credit issues
            }
        }
        
        return new BulkCreateJobResponse(
            created,
            existing,
            request.jobs().size(),
            created.size(),
            existing.size()
        );
    }
    
    public Optional<JobSummary> getJob(UUID jobId) {
        return jobRepository.findById(jobId)
            .map(job -> toJobSummary(job, getAttemptsCount(jobId)));
    }
    
    public List<JobSummary> getJobsForUser(UUID userId, int limit, JobStatus status) {
        List<RegistrationJob> jobs;
        if (status != null) {
            jobs = jobRepository.findByUserIdAndStatusOrderByCreatedAtDesc(userId, status, limit);
        } else {
            jobs = jobRepository.findByUserIdOrderByCreatedAtDesc(userId, limit);
        }
        
        return jobs.stream()
            .map(job -> toJobSummary(job, getAttemptsCount(job.id())))
            .toList();
    }
    
    @Transactional
    public boolean markReady(UUID jobId) {
        int updated = jobRepository.markReady(jobId, Instant.now());
        return updated > 0;
    }
    
    @Transactional
    public boolean transition(UUID jobId, JobStatus fromStatus, JobStatus toStatus) {
        int updated = jobRepository.transition(jobId, fromStatus, toStatus, Instant.now());
        return updated > 0;
    }
    
    @Transactional
    public boolean markSucceededIfNot(UUID jobId) {
        int updated = jobRepository.markSucceededIfNot(jobId, Instant.now());
        return updated > 0;
    }
    
    @Transactional
    public boolean markFailed(UUID jobId) {
        int updated = jobRepository.markFailed(jobId, Instant.now());
        return updated > 0;
    }
    
    public List<RegistrationJob> selectPendingWithinHorizon(Instant cutoff) {
        return jobRepository.selectPendingWithinHorizon(cutoff);
    }
    
    private JobSummary toJobSummary(RegistrationJob job, int attemptsCount) {
        return new JobSummary(
            job.id(),
            job.status(),
            job.startAt(),
            job.courseSubjectId(),
            job.periodId(),
            attemptsCount,
            job.successAt(),
            job.billed()
        );
    }
    
    private int getAttemptsCount(UUID jobId) {
        return attemptRepository.countByJobId(jobId);
    }
    
    public List<JobAttemptSummary> getJobAttempts(UUID jobId, boolean includeOld) {
        // First verify the job exists
        if (!jobRepository.findById(jobId).isPresent()) {
            throw new JobNotFoundException("Job not found: " + jobId);
        }
        
        List<com.tcrx.domain.model.RegistrationJobAttempt> attempts;
        if (includeOld) {
            attempts = attemptRepository.findByJobIdOrderByAttemptNumberDesc(jobId);
        } else {
            // Get retention threshold from configuration (7 days default)
            Instant retentionThreshold = Instant.now().minusSeconds(7 * 24 * 60 * 60);
            attempts = attemptRepository.findByJobIdAndStartedAtAfterOrderByAttemptNumberDesc(jobId, retentionThreshold);
        }
        
        return attempts.stream()
            .map(this::mapToAttemptSummary)
            .toList();
    }
    
    private JobAttemptSummary mapToAttemptSummary(com.tcrx.domain.model.RegistrationJobAttempt attempt) {
        return new JobAttemptSummary(
            attempt.id(),
            attempt.jobId(),
            attempt.attemptNumber(),
            attempt.status(),
            attempt.startedAt(),
            attempt.endedAt(),
            attempt.httpStatus(),
            attempt.errorCode(),
            attempt.latencyMs(),
            attempt.message()
        );
    }
    
    public static class InsufficientCreditsException extends RuntimeException {
        public InsufficientCreditsException(String message) {
            super(message);
        }
    }
    
    public static class JobNotFoundException extends RuntimeException {
        public JobNotFoundException(String message) {
            super(message);
        }
    }
}
