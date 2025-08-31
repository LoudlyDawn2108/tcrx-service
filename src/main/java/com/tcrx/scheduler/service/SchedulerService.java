package com.tcrx.scheduler.service;

import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.jobs.service.JobService;
import com.tcrx.scheduler.config.SchedulerProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Main scheduler service that promotes PENDING jobs to READY and schedules them for dispatch.
 * 
 * This service:
 * 1. Runs promotion cycles every second with PostgreSQL advisory lock leadership
 * 2. Promotes PENDING jobs within the prefetch horizon to READY
 * 3. Adds promoted jobs to an in-memory dispatch heap
 * 4. Runs a separate dispatch loop that sends jobs to the dispatch channel at their exact start time
 */
@Service
public class SchedulerService {
    
    private static final Logger logger = LoggerFactory.getLogger(SchedulerService.class);
    
    private final SchedulerProperties properties;
    private final JobService jobService;
    private final AdvisoryLockService lockService;
    private final DispatchChannel dispatchChannel;
    private final TimeProvider timeProvider;
    private final DispatchHeap dispatchHeap;
    
    // Metrics
    private final Counter promotedJobsCounter;
    private final Gauge heapSizeGauge;
    
    // Execution control
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ScheduledExecutorService schedulerExecutor;
    private final ScheduledExecutorService dispatchExecutor;
    
    public SchedulerService(
            SchedulerProperties properties,
            JobService jobService,
            AdvisoryLockService lockService,
            DispatchChannel dispatchChannel,
            TimeProvider timeProvider,
            MeterRegistry meterRegistry
    ) {
        this.properties = properties;
        this.jobService = jobService;
        this.lockService = lockService;
        this.dispatchChannel = dispatchChannel;
        this.timeProvider = timeProvider;
        this.dispatchHeap = new DispatchHeap();
        
        // Create thread pools
        this.schedulerExecutor = new ScheduledThreadPoolExecutor(1, r -> {
            Thread t = new Thread(r, "scheduler-promotion");
            t.setDaemon(true);
            return t;
        });
        
        this.dispatchExecutor = new ScheduledThreadPoolExecutor(1, r -> {
            Thread t = new Thread(r, "scheduler-dispatch");
            t.setDaemon(true);
            return t;
        });
        
        // Setup metrics
        this.promotedJobsCounter = Counter.builder("scheduler.promoted.count")
                .description("Number of jobs promoted from PENDING to READY")
                .register(meterRegistry);
        
        this.heapSizeGauge = Gauge.builder("scheduler.heap.size", this, s -> (double) s.dispatchHeap.size())
                .description("Number of jobs waiting in the dispatch heap")
                .register(meterRegistry);
        
        logger.info("Scheduler service initialized with prefetch horizon: {}s, clock skew tolerance: {}ms",
                properties.prefetchHorizonSeconds(), properties.clockSkewToleranceMs());
    }
    
    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (running.compareAndSet(false, true)) {
            logger.info("Starting scheduler service");
            
            // Start promotion cycle every second
            schedulerExecutor.scheduleAtFixedRate(
                this::runPromotionCycle,
                0,
                1,
                TimeUnit.SECONDS
            );
            
            // Start dispatch loop
            dispatchExecutor.submit(this::runDispatchLoop);
            
            logger.info("Scheduler service started");
        }
    }
    
    /**
     * Manually start the scheduler for testing purposes.
     * Package-private for testing.
     */
    void startManually() {
        start();
    }
    
    @PreDestroy
    public void stop() {
        if (running.compareAndSet(true, false)) {
            logger.info("Stopping scheduler service");
            
            // Shutdown executors
            schedulerExecutor.shutdown();
            dispatchExecutor.shutdown();
            
            try {
                if (!schedulerExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    schedulerExecutor.shutdownNow();
                }
                if (!dispatchExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    dispatchExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                schedulerExecutor.shutdownNow();
                dispatchExecutor.shutdownNow();
            }
            
            // Release any held locks
            lockService.releaseSchedulerLock();
            
            // Clear in-memory state
            dispatchHeap.clear();
            dispatchChannel.clear();
            
            logger.info("Scheduler service stopped");
        }
    }
    
    /**
     * Runs one promotion cycle if this instance can acquire leadership.
     * Package-private for testing.
     */
    void runPromotionCycle() {
        if (!running.get()) {
            return;
        }
        
        try {
            // Attempt to acquire leadership
            if (!lockService.tryAcquireSchedulerLock()) {
                return; // Another instance is leader
            }
            
            try {
                performPromotion();
            } finally {
                // Always release the lock after the cycle
                lockService.releaseSchedulerLock();
            }
            
        } catch (Exception e) {
            logger.error("Error in promotion cycle", e);
        }
    }
    
    /**
     * Performs the actual job promotion logic.
     * Package-private for testing.
     */
    void performPromotion() {
        Instant now = timeProvider.now();
        Instant cutoff = now.plusSeconds(properties.prefetchHorizonSeconds());
        
        logger.debug("Running promotion cycle with cutoff: {}", cutoff);
        
        try {
            // Select PENDING jobs within the horizon with FOR UPDATE SKIP LOCKED
            List<RegistrationJob> pendingJobs = jobService.selectPendingWithinHorizon(cutoff);
            
            if (pendingJobs.isEmpty()) {
                logger.trace("No jobs to promote in this cycle");
                return;
            }
            
            logger.debug("Found {} jobs to promote", pendingJobs.size());
            
            int promoted = 0;
            for (RegistrationJob job : pendingJobs) {
                try {
                    // Mark job as READY
                    boolean success = jobService.markReady(job.id());
                    
                    if (success) {
                        // Add to dispatch heap
                        dispatchHeap.add(job.id(), job.startAt());
                        promoted++;
                        
                        logger.debug("Promoted job {} to READY, scheduled for dispatch at {}", 
                                job.id(), job.startAt());
                    } else {
                        logger.debug("Job {} was already promoted by another process", job.id());
                    }
                    
                } catch (Exception e) {
                    logger.error("Error promoting job {}", job.id(), e);
                }
            }
            
            if (promoted > 0) {
                promotedJobsCounter.increment(promoted);
                logger.info("Promoted {} jobs to READY", promoted);
            }
            
        } catch (Exception e) {
            logger.error("Error during job promotion", e);
        }
    }
    
    /**
     * Continuously runs the dispatch loop to send jobs to the dispatch channel at their exact start time.
     */
    private void runDispatchLoop() {
        logger.info("Starting dispatch loop");
        
        while (running.get()) {
            try {
                DispatchHeap.ScheduledJob nextJob = dispatchHeap.peek();
                
                if (nextJob == null) {
                    // No jobs to dispatch, sleep briefly
                    Thread.sleep(100);
                    continue;
                }
                
                Instant now = timeProvider.now();
                Instant dispatchTime = nextJob.startAt().minusMillis(properties.clockSkewToleranceMs());
                
                if (now.isBefore(dispatchTime)) {
                    // Too early to dispatch, calculate sleep time
                    long sleepMs = Duration.between(now, dispatchTime).toMillis();
                    
                    if (sleepMs > 1000) {
                        // Sleep for at most 1 second to check for new jobs
                        Thread.sleep(1000);
                    } else {
                        Thread.sleep(Math.max(sleepMs, 10)); // Minimum 10ms sleep
                    }
                    continue;
                }
                
                // Time to dispatch this job
                DispatchHeap.ScheduledJob jobToDispatch = dispatchHeap.poll();
                
                if (jobToDispatch != null) {
                    dispatchChannel.dispatch(jobToDispatch.jobId());
                    
                    logger.debug("Dispatched job {} at {} (scheduled for {})", 
                            jobToDispatch.jobId(), now, jobToDispatch.startAt());
                }
                
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                logger.error("Error in dispatch loop", e);
                
                try {
                    Thread.sleep(100); // Brief pause before retrying
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        
        logger.info("Dispatch loop stopped");
    }
    
    /**
     * Returns the current size of the dispatch heap.
     * Used for monitoring and testing.
     */
    public int getHeapSize() {
        return dispatchHeap.size();
    }
    
    /**
     * Returns the current size of the dispatch channel.
     * Used for monitoring and testing.
     */
    public int getDispatchChannelSize() {
        return dispatchChannel.size();
    }
    
    /**
     * Checks if the scheduler is currently running.
     */
    public boolean isRunning() {
        return running.get();
    }
    
    /**
     * Manually adds a job to the dispatch heap for testing.
     * Package-private for testing only.
     */
    void addJobToHeap(UUID jobId, Instant startAt) {
        dispatchHeap.add(jobId, startAt);
    }
}
