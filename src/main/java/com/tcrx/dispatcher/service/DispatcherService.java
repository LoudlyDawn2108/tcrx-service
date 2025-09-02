package com.tcrx.dispatcher.service;

import com.tcrx.dispatcher.config.DispatcherProperties;
import com.tcrx.jobs.model.JobStatus;
import com.tcrx.jobs.model.RegistrationJob;
import com.tcrx.jobs.model.RegistrationJobAttempt;
import com.tcrx.jobs.model.RegistrationJobAttempt.AttemptStatus;
import com.tcrx.jobs.api.JobService;
import com.tcrx.infrastructure.api.TimeService;
import com.tcrx.infrastructure.api.MetricsCollector;
import com.tcrx.events.api.EventPublisher;
import com.tcrx.events.dto.JobSucceededEvent;
import com.tcrx.events.dto.JobStatusUpdateEvent;
import com.tcrx.scheduler.service.DispatchChannel;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Service that dispatches and executes registration jobs with retry logic.
 * Consumes job IDs from DispatchChannel and processes them with configured retry parameters.
 */
@Service
public class DispatcherService {
    
    private static final Logger logger = LoggerFactory.getLogger(DispatcherService.class);
    
    private final DispatchChannel dispatchChannel;
    private final JobService jobService;
    private final UpstreamRegistrationService upstreamService;
    private final EventPublisher eventPublisher;
    private final BillingService billingService;
    private final TimeService timeService;
    private final DispatcherProperties properties;
    private final MetricsCollector metricsCollector;
    
    private final ExecutorService executorService;
    private final AtomicBoolean running = new AtomicBoolean(false);
    
    public DispatcherService(
            DispatchChannel dispatchChannel,
            JobService jobService,
            UpstreamRegistrationService upstreamService,
            EventPublisher eventPublisher,
            BillingService billingService,
            TimeService timeService,
            DispatcherProperties properties,
            MetricsCollector metricsCollector) {
        this.dispatchChannel = dispatchChannel;
        this.jobService = jobService;
        this.upstreamService = upstreamService;
        this.eventPublisher = eventPublisher;
        this.billingService = billingService;
        this.timeService = timeService;
        this.properties = properties;
        this.metricsCollector = metricsCollector;
        
        // Create executor service with configurable thread pool
        // For now, use a single thread - can be made configurable later
        this.executorService = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "dispatcher-worker");
            t.setDaemon(false);
            return t;
        });
    }
    
    @PostConstruct
    public void start() {
        if (running.compareAndSet(false, true)) {
            logger.info("Starting DispatcherService with config: maxAttempts={}, maxDurationMs={}, intervalMs={}, timeoutMs={}",
                       properties.retry().maxAttempts(),
                       properties.retry().maxDurationMs(),
                       properties.retry().intervalMs(),
                       properties.attempt().timeoutMs());
            
            // TODO: Implement stale IN_PROGRESS job recovery (Phase 11)
            // Need to find jobs that have been IN_PROGRESS for too long and mark them for retry
            
            executorService.submit(this::dispatchLoop);
        }
    }
    
    @PreDestroy
    public void stop() {
        if (running.compareAndSet(true, false)) {
            logger.info("Stopping DispatcherService");
            executorService.shutdown();
        }
    }
    
    /**
     * Main dispatch loop that processes jobs from the channel.
     */
    private void dispatchLoop() {
        while (running.get()) {
            try {
                UUID jobId = dispatchChannel.take();
                if (jobId != null) {
                    processJob(jobId);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.info("Dispatcher loop interrupted");
                break;
            } catch (Exception e) {
                logger.error("Error in dispatcher loop", e);
                // Continue processing other jobs
            }
        }
        logger.info("Dispatcher loop ended");
    }
    
    /**
     * Processes a single job through the complete retry cycle.
     */
    @Transactional
    public void processJob(UUID jobId) {
        logger.debug("Processing job {}", jobId);
        
                // Try to transition job from READY to IN_PROGRESS atomically
        Instant now = timeService.now();
        boolean transitioned = jobService.transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now);
        
        if (!transitioned) {
            logger.debug("Job {} already taken by another dispatcher or not in READY state", jobId);
            return;
        }
        
        logger.info("Job {} transitioned to IN_PROGRESS", jobId);
        
        // Update metrics - job is now active
        metricsCollector.incrementActiveJobs();
        metricsCollector.decrementQueueDepth();
        
        // Get the job details
        RegistrationJob job = jobService.findJobById(jobId);
        if (job == null) {
            logger.error("Job {} not found after transition", jobId);
            metricsCollector.decrementActiveJobs(); // Rollback metrics
            return;
        }
        
        // Start the retry loop
        executeRetryLoop(job);
    }
    
    /**
     * Executes the retry loop for a job until success or termination conditions are met.
     */
    private void executeRetryLoop(RegistrationJob job) {
        Instant jobStartTime = timeService.now();
        int attemptNumber = 0;
        
        while (true) {
            attemptNumber++;
            
            logger.debug("Starting attempt {} for job {}", attemptNumber, job.id());
            
            // Publish attempt started event
            eventPublisher.publishJobStatusUpdate(new JobStatusUpdateEvent(
                job.id(), 
                job.userId(), 
                "ATTEMPT_STARTED", 
                "Starting attempt " + attemptNumber,
                timeService.now()
            ));
            
            // Record attempt start
            RegistrationJobAttempt attempt = jobService.createAttempt(job.id(), attemptNumber);
            
            // Execute the registration attempt
            Instant attemptStart = timeService.now();
            UpstreamRegistrationService.RegistrationResult result = executeAttempt(job, attempt);
            Duration attemptDuration = Duration.between(attemptStart, timeService.now());
            
            // Update metrics
            metricsCollector.recordAttemptStarted();
            
            // Complete the attempt record
            AttemptStatus attemptStatus = determineAttemptStatus(result);
            jobService.completeAttempt(attempt.id(), attemptStatus, result.httpStatus(), result.errorCode(), result.message());
            
            // Publish attempt completed event
            eventPublisher.publishJobStatusUpdate(new JobStatusUpdateEvent(
                job.id(), 
                job.userId(), 
                "ATTEMPT_COMPLETED", 
                "Attempt " + attemptNumber + " " + (attemptStatus == AttemptStatus.SUCCESS ? "succeeded" : "failed") + ": " + result.message(),
                timeService.now()
            ));
            
            // Check if this attempt succeeded
            if (attemptStatus == AttemptStatus.SUCCESS) {
                metricsCollector.recordAttemptSuccess(attemptDuration);
                Duration timeToSuccess = Duration.between(jobStartTime, timeService.now());
                metricsCollector.recordJobTimeToSuccess(timeToSuccess);
                handleJobSuccess(job, attemptNumber);
                return;
            }
            
            metricsCollector.recordAttemptFailure(attemptDuration);
            
            // Check for terminal failure
            if (result.isTerminalFailure()) {
                logger.info("Job {} failed with terminal error: {}", job.id(), result.message());
                handleJobFailure(job, attemptNumber, "Terminal failure: " + result.message());
                return;
            }
            
            // Check retry termination conditions
            Instant now = timeService.now();
            long elapsedMs = now.toEpochMilli() - jobStartTime.toEpochMilli();
            
            if (attemptNumber >= properties.retry().maxAttempts()) {
                logger.info("Job {} failed after {} attempts (max attempts reached)", job.id(), attemptNumber);
                handleJobFailure(job, attemptNumber, "Maximum attempts reached");
                return;
            }
            
            if (elapsedMs >= properties.retry().maxDurationMs()) {
                logger.info("Job {} failed after {}ms (max duration reached)", job.id(), elapsedMs);
                handleJobFailure(job, attemptNumber, "Maximum duration reached");
                return;
            }
            
            // Sleep before next retry (if interval > 0)
            if (properties.retry().intervalMs() > 0) {
                try {
                    Thread.sleep(properties.retry().intervalMs());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.info("Retry sleep interrupted for job {}", job.id());
                    handleJobFailure(job, attemptNumber, "Interrupted during retry");
                    return;
                }
            }
        }
    }
    
    /**
     * Executes a single registration attempt.
     */
    private UpstreamRegistrationService.RegistrationResult executeAttempt(
            RegistrationJob job, 
            RegistrationJobAttempt attempt) {
        try {
            return upstreamService.register(
                job.userId().toString(),
                job.courseSubjectId(),
                job.periodId(),
                properties.attempt().timeoutMs()
            );
        } catch (Exception e) {
            logger.error("Unexpected error during registration attempt for job {}", job.id(), e);
            return UpstreamRegistrationService.RegistrationResult.error(
                "Unexpected error: " + e.getMessage(), 0
            );
        }
    }
    
    /**
     * Determines the attempt status based on the registration result.
     */
    private AttemptStatus determineAttemptStatus(UpstreamRegistrationService.RegistrationResult result) {
        if (result.success()) {
            return AttemptStatus.SUCCESS;
        } else if ("TIMEOUT".equals(result.errorCode())) {
            return AttemptStatus.TIMEOUT;
        } else if ("ERROR".equals(result.errorCode())) {
            return AttemptStatus.FAILED; // Generic error
        } else {
            return AttemptStatus.FAILED;
        }
    }
    
    /**
     * Handles job success: marks job as succeeded and handles billing.
     */
    @Transactional
    public void handleJobSuccess(RegistrationJob job, int totalAttempts) {
        Instant now = timeService.now();
        
        // Atomically mark job as succeeded (if not already)
        boolean updated = jobService.markJobSucceeded(job.id(), now);
        
        if (updated) {
            logger.info("Job {} succeeded after {} attempts", job.id(), totalAttempts);
            
            // Record job success metrics
            metricsCollector.recordJobSucceeded();
            metricsCollector.decrementActiveJobs();
            
            // Attempt billing
            boolean billingSuccess = billingService.billForSuccess(job.userId(), job.id(), 1); // TODO: get price from config
            
            if (billingSuccess) {
                // Mark as billed
                jobService.markJobBilled(job.id(), now);
                logger.info("Successfully billed user {} for job {}", job.userId(), job.id());
            } else {
                // Billing failed - job remains SUCCEEDED but unbilled
                logger.warn("Billing failed for job {} user {} - job succeeded but unbilled", job.id(), job.userId());
            }
            
            // Publish success event
            eventPublisher.publishJobSucceeded(new JobSucceededEvent(
                job.id(),
                job.userId(),
                job.courseSubjectId(),
                String.valueOf(job.periodId()),
                totalAttempts,
                now
            ));
        } else {
            logger.debug("Job {} was already marked as succeeded", job.id());
        }
    }
    
    /**
     * Handles job failure: marks job as failed.
     */
    @Transactional
    public void handleJobFailure(RegistrationJob job, int totalAttempts, String reason) {
        Instant now = timeService.now();
        
        boolean updated = jobService.markJobFailed(job.id(), now);
        
        if (updated) {
            logger.info("Job {} failed after {} attempts: {}", job.id(), totalAttempts, reason);
            
            // Record job failure metrics
            metricsCollector.recordJobFailed();
            metricsCollector.decrementActiveJobs();
            
            // Publish failure event
            eventPublisher.publishJobStatusUpdate(new JobStatusUpdateEvent(
                job.id(),
                job.userId(),
                "FAILED",
                "Job failed after " + totalAttempts + " attempts: " + reason,
                now
            ));
        }
    }
    
    /**
     * Returns whether the dispatcher is currently running.
     */
    public boolean isRunning() {
        return running.get();
    }
    
    /**
     * Returns the current size of the dispatch queue.
     */
    public int getQueueSize() {
        return dispatchChannel.size();
    }
}
