package com.tcrx.dispatcher.service;

import com.tcrx.dispatcher.config.DispatcherProperties;
import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.model.RegistrationJobAttempt;
import com.tcrx.domain.model.RegistrationJobAttempt.AttemptStatus;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.scheduler.service.DispatchChannel;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final RegistrationJobRepository jobRepository;
    private final RegistrationJobAttemptRepository attemptRepository;
    private final UpstreamRegistrationService upstreamService;
    private final JobEventPublisher eventPublisher;
    private final BillingService billingService;
    private final TimeProvider timeProvider;
    private final DispatcherProperties properties;
    
    // Metrics
    private final Counter attemptsTotal;
    private final Counter attemptsSuccess;
    private final Counter attemptsFailure;
    private final Timer attemptLatency;
    private final DistributionSummary attemptsPerJobSuccess;
    
    private final ExecutorService executorService;
    private final AtomicBoolean running = new AtomicBoolean(false);
    
    public DispatcherService(
            DispatchChannel dispatchChannel,
            RegistrationJobRepository jobRepository,
            RegistrationJobAttemptRepository attemptRepository,
            UpstreamRegistrationService upstreamService,
            JobEventPublisher eventPublisher,
            BillingService billingService,
            TimeProvider timeProvider,
            DispatcherProperties properties,
            MeterRegistry meterRegistry) {
        this.dispatchChannel = dispatchChannel;
        this.jobRepository = jobRepository;
        this.attemptRepository = attemptRepository;
        this.upstreamService = upstreamService;
        this.eventPublisher = eventPublisher;
        this.billingService = billingService;
        this.timeProvider = timeProvider;
        this.properties = properties;
        
        // Initialize metrics
        this.attemptsTotal = Counter.builder("registration.attempts.total")
                .description("Total number of registration attempts")
                .register(meterRegistry);
        this.attemptsSuccess = Counter.builder("registration.attempts.success")
                .description("Number of successful registration attempts")
                .register(meterRegistry);
        this.attemptsFailure = Counter.builder("registration.attempts.failure")
                .description("Number of failed registration attempts")
                .register(meterRegistry);
        this.attemptLatency = Timer.builder("registration.attempt.latency")
                .description("Registration attempt latency")
                .register(meterRegistry);
        this.attemptsPerJobSuccess = DistributionSummary.builder("registration.attempts.per.job.success")
                .description("Number of attempts per successful job")
                .register(meterRegistry);
        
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
        Instant now = timeProvider.now();
        int updated = jobRepository.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now);
        
        if (updated == 0) {
            logger.debug("Job {} already taken by another dispatcher or not in READY state", jobId);
            return;
        }
        
        logger.info("Job {} transitioned to IN_PROGRESS", jobId);
        
        // Get the job details
        RegistrationJob job = jobRepository.findById(jobId).orElse(null);
        if (job == null) {
            logger.error("Job {} not found after transition", jobId);
            return;
        }
        
        // Start the retry loop
        executeRetryLoop(job);
    }
    
    /**
     * Executes the retry loop for a job until success or termination conditions are met.
     */
    private void executeRetryLoop(RegistrationJob job) {
        Instant jobStartTime = timeProvider.now();
        int attemptNumber = 0;
        
        while (true) {
            attemptNumber++;
            
            logger.debug("Starting attempt {} for job {}", attemptNumber, job.id());
            
            // Publish attempt started event
            eventPublisher.publishAttemptStarted(job.id(), job.userId(), attemptNumber);
            
            // Record attempt start
            RegistrationJobAttempt attempt = RegistrationJobAttempt.start(job.id(), attemptNumber);
            attempt = attemptRepository.save(attempt);
            
            // Execute the registration attempt
            UpstreamRegistrationService.RegistrationResult result = executeAttempt(job, attempt);
            
            // Update metrics
            attemptsTotal.increment();
            attemptLatency.record(result.latencyMs(), java.util.concurrent.TimeUnit.MILLISECONDS);
            
            // Complete the attempt record
            AttemptStatus attemptStatus = determineAttemptStatus(result);
            attempt = attempt.complete(attemptStatus, result.httpStatus(), result.errorCode(), result.message());
            attemptRepository.save(attempt);
            
            // Publish attempt completed event
            eventPublisher.publishAttemptCompleted(job.id(), job.userId(), attemptNumber, 
                                                 attemptStatus == AttemptStatus.SUCCESS, result.message());
            
            // Check if this attempt succeeded
            if (attemptStatus == AttemptStatus.SUCCESS) {
                attemptsSuccess.increment();
                attemptsPerJobSuccess.record(attemptNumber);
                handleJobSuccess(job, attemptNumber);
                return;
            }
            
            attemptsFailure.increment();
            
            // Check for terminal failure
            if (result.isTerminalFailure()) {
                logger.info("Job {} failed with terminal error: {}", job.id(), result.message());
                handleJobFailure(job, attemptNumber, "Terminal failure: " + result.message());
                return;
            }
            
            // Check retry termination conditions
            Instant now = timeProvider.now();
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
        Instant now = timeProvider.now();
        
        // Atomically mark job as succeeded (if not already)
        int updated = jobRepository.markSucceededIfNot(job.id(), now);
        
        if (updated > 0) {
            logger.info("Job {} succeeded after {} attempts", job.id(), totalAttempts);
            
            // Attempt billing
            boolean billingSuccess = billingService.billForSuccess(job.userId(), job.id(), 1); // TODO: get price from config
            
            if (billingSuccess) {
                // Mark as billed
                jobRepository.markBilled(job.id(), now);
                logger.info("Successfully billed user {} for job {}", job.userId(), job.id());
            } else {
                // Billing failed - job remains SUCCEEDED but unbilled
                // TODO: Consider marking as SUCCEEDED_UNPAID or implementing retry logic
                logger.warn("Billing failed for job {} user {} - job succeeded but unbilled", job.id(), job.userId());
            }
            
            // Publish success event
            eventPublisher.publishJobSucceeded(job.id(), job.userId(), totalAttempts);
        } else {
            logger.debug("Job {} was already marked as succeeded", job.id());
        }
    }
    
    /**
     * Handles job failure: marks job as failed.
     */
    @Transactional
    public void handleJobFailure(RegistrationJob job, int totalAttempts, String reason) {
        Instant now = timeProvider.now();
        
        int updated = jobRepository.markFailed(job.id(), now);
        
        if (updated > 0) {
            logger.info("Job {} failed after {} attempts: {}", job.id(), totalAttempts, reason);
            
            // Publish failure event
            eventPublisher.publishJobFailed(job.id(), job.userId(), totalAttempts, reason);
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
