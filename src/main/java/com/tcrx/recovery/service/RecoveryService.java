package com.tcrx.recovery.service;

import com.tcrx.domain.model.MaintenancePurgeLog;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.repository.MaintenancePurgeLogRepository;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.recovery.config.RecoveryProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Service responsible for crash recovery and maintenance operations.
 * 
 * Handles:
 * - Startup recovery of stale IN_PROGRESS jobs
 * - Scheduled purge of old attempts
 * - Recovery metrics
 */
@Service
public class RecoveryService {
    
    private static final Logger logger = LoggerFactory.getLogger(RecoveryService.class);
    
    private final RegistrationJobRepository jobRepository;
    private final RegistrationJobAttemptRepository attemptRepository;
    private final MaintenancePurgeLogRepository purgeLogRepository;
    private final TimeProvider timeProvider;
    private final RecoveryProperties recoveryProperties;
    
    private final Counter jobsRequeuedCounter;
    private final Counter attemptsRemovedCounter;
    
    @Value("${registration.attempt.timeoutMs}")
    private long attemptTimeoutMs;
    
    @Value("${jobs.attemptRetentionDays}")
    private int attemptRetentionDays;

    public RecoveryService(
            RegistrationJobRepository jobRepository,
            RegistrationJobAttemptRepository attemptRepository,
            MaintenancePurgeLogRepository purgeLogRepository,
            TimeProvider timeProvider,
            RecoveryProperties recoveryProperties,
            MeterRegistry meterRegistry) {
        this.jobRepository = jobRepository;
        this.attemptRepository = attemptRepository;
        this.purgeLogRepository = purgeLogRepository;
        this.timeProvider = timeProvider;
        this.recoveryProperties = recoveryProperties;
        
        this.jobsRequeuedCounter = Counter.builder("tcrx.recovery.jobs.requeued")
                .description("Number of stale IN_PROGRESS jobs recovered to READY")
                .register(meterRegistry);
                
        this.attemptsRemovedCounter = Counter.builder("tcrx.purge.attempts.removed")
                .description("Number of old attempts purged")
                .register(meterRegistry);
    }
    
    /**
     * Startup recovery of stale IN_PROGRESS jobs.
     * Called automatically after application startup.
     */
    @PostConstruct
    @Transactional
    public void performStartupRecovery() {
        logger.info("Starting crash recovery for stale IN_PROGRESS jobs");
        
        Instant now = timeProvider.now();
        
        // Calculate stale threshold based on configured threshold and attempt timeout
        long thresholdMs = Math.max(recoveryProperties.staleJobThresholdMs(), 2 * attemptTimeoutMs);
        Instant staleThreshold = now.minusMillis(thresholdMs);
        
        List<RegistrationJob> staleJobs = jobRepository.findStaleInProgressJobs(staleThreshold);
        
        if (staleJobs.isEmpty()) {
            logger.info("No stale IN_PROGRESS jobs found");
            return;
        }
        
        // Batch recovery to avoid transaction timeouts
        int batchSize = recoveryProperties.maxRecoveryBatchSize();
        int recovered = 0;
        
        for (int i = 0; i < staleJobs.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, staleJobs.size());
            List<RegistrationJob> batch = staleJobs.subList(i, endIndex);
            
            List<UUID> jobIds = batch.stream()
                    .map(RegistrationJob::id)
                    .toList();
                    
            int batchRecovered = jobRepository.markJobsReady(jobIds, now);
            recovered += batchRecovered;
            
            logger.info("Recovered batch of {} stale jobs (batch {}/{})", 
                    batchRecovered, (i / batchSize) + 1, 
                    (staleJobs.size() + batchSize - 1) / batchSize);
        }
        
        jobsRequeuedCounter.increment(recovered);
        logger.info("Crash recovery completed: {} stale IN_PROGRESS jobs marked as READY", recovered);
    }
    
    /**
     * Scheduled purge of old attempts.
     * Runs daily at 2 AM.
     */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void purgeOldAttempts() {
        logger.info("Starting scheduled purge of old attempts");
        
        Instant cutoff = timeProvider.now().minus(Duration.ofDays(attemptRetentionDays));
        
        int purgedCount = attemptRepository.deleteOlderThan(cutoff);
        
        if (purgedCount > 0) {
            // Log the purge operation
            MaintenancePurgeLog purgeLog = MaintenancePurgeLog.create("registration_job_attempts", purgedCount);
            purgeLogRepository.save(purgeLog);
            
            attemptsRemovedCounter.increment(purgedCount);
            logger.info("Purged {} old attempts older than {} (retention: {} days)", 
                    purgedCount, cutoff, attemptRetentionDays);
        } else {
            logger.info("No old attempts to purge (cutoff: {}, retention: {} days)", 
                    cutoff, attemptRetentionDays);
        }
    }
    
    /**
     * Get list of stale IN_PROGRESS jobs that would be recovered.
     * Used by admin endpoint for preview.
     */
    @Transactional(readOnly = true)
    public List<RegistrationJob> getStaleJobs() {
        Instant now = timeProvider.now();
        long thresholdMs = Math.max(recoveryProperties.staleJobThresholdMs(), 2 * attemptTimeoutMs);
        Instant staleThreshold = now.minusMillis(thresholdMs);
        
        return jobRepository.findStaleInProgressJobs(staleThreshold);
    }
    
    /**
     * Preview how many attempts would be purged.
     * Used by admin endpoint for preview.
     */
    @Transactional(readOnly = true)
    public long previewPurgeCount() {
        Instant cutoff = timeProvider.now().minus(Duration.ofDays(attemptRetentionDays));
        return attemptRepository.countByStartedAtBefore(cutoff);
    }
}
