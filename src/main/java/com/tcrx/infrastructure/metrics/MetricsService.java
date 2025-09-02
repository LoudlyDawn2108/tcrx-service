package com.tcrx.infrastructure.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Service for recording application-specific metrics using Micrometer.
 * Provides counters, gauges, and timers for tracking job and attempt lifecycle events.
 */
@Service
public class MetricsService {

    private final MeterRegistry meterRegistry;
    
    // Counters
    private final Counter jobsSubmittedCounter;
    private final Counter jobsSucceededCounter;
    private final Counter jobsFailedCounter;
    private final Counter attemptsTotal;
    private final Counter attemptsSuccess;
    private final Counter attemptsFailure;
    
    // Timers
    private final Timer attemptLatencyTimer;
    private final Timer jobTimeToSuccessTimer;
    
    // Gauges (using AtomicInteger for thread safety)
    private final AtomicInteger activeJobsGauge = new AtomicInteger(0);
    private final AtomicInteger queueDepthGauge = new AtomicInteger(0);

    public MetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        
        // Initialize counters
        this.jobsSubmittedCounter = Counter.builder("tcrx.jobs.submitted")
                .description("Total number of jobs submitted")
                .register(meterRegistry);
                
        this.jobsSucceededCounter = Counter.builder("tcrx.jobs.succeeded")
                .description("Total number of jobs that succeeded")
                .register(meterRegistry);
                
        this.jobsFailedCounter = Counter.builder("tcrx.jobs.failed")
                .description("Total number of jobs that failed")
                .register(meterRegistry);
                
        this.attemptsTotal = Counter.builder("tcrx.attempts.total")
                .description("Total number of job attempts")
                .register(meterRegistry);
                
        this.attemptsSuccess = Counter.builder("tcrx.attempts.success")
                .description("Total number of successful attempts")
                .register(meterRegistry);
                
        this.attemptsFailure = Counter.builder("tcrx.attempts.failure")
                .description("Total number of failed attempts")
                .register(meterRegistry);
        
        // Initialize timers
        this.attemptLatencyTimer = Timer.builder("tcrx.attempts.latency")
                .description("Latency of job attempts")
                .register(meterRegistry);
                
        this.jobTimeToSuccessTimer = Timer.builder("tcrx.job.timeToSuccess")
                .description("Time from job submission to success")
                .register(meterRegistry);
        
        // Initialize gauges
        Gauge.builder("tcrx.jobs.active", activeJobsGauge, value -> value.get())
                .description("Current number of jobs in progress")
                .register(meterRegistry);
                
        Gauge.builder("tcrx.jobs.queueDepth", queueDepthGauge, value -> value.get())
                .description("Current number of jobs pending or ready")
                .register(meterRegistry);
    }

    // Job lifecycle metrics
    public void recordJobSubmitted() {
        jobsSubmittedCounter.increment();
    }

    public void recordJobSucceeded() {
        jobsSucceededCounter.increment();
    }

    public void recordJobFailed() {
        jobsFailedCounter.increment();
    }

    public void recordJobTimeToSuccess(Duration duration) {
        jobTimeToSuccessTimer.record(duration);
    }

    // Attempt metrics
    public void recordAttemptStarted() {
        attemptsTotal.increment();
    }

    public void recordAttemptSuccess(Duration latency) {
        attemptsSuccess.increment();
        attemptLatencyTimer.record(latency);
    }

    public void recordAttemptFailure(Duration latency) {
        attemptsFailure.increment();
        attemptLatencyTimer.record(latency);
    }

    // Gauge updates
    public void updateActiveJobs(int count) {
        activeJobsGauge.set(count);
    }

    public void updateQueueDepth(int count) {
        queueDepthGauge.set(count);
    }

    public void incrementActiveJobs() {
        activeJobsGauge.incrementAndGet();
    }

    public void decrementActiveJobs() {
        activeJobsGauge.decrementAndGet();
    }

    public void incrementQueueDepth() {
        queueDepthGauge.incrementAndGet();
    }

    public void decrementQueueDepth() {
        queueDepthGauge.decrementAndGet();
    }

    // Getter methods for metrics values (useful for the metrics summary API)
    public double getJobsSubmitted() {
        return jobsSubmittedCounter.count();
    }

    public double getJobsSucceeded() {
        return jobsSucceededCounter.count();
    }

    public double getJobsFailed() {
        return jobsFailedCounter.count();
    }

    public double getAttemptsTotal() {
        return attemptsTotal.count();
    }

    public double getAttemptsSuccess() {
        return attemptsSuccess.count();
    }

    public double getAttemptsFailure() {
        return attemptsFailure.count();
    }

    public int getActiveJobs() {
        return activeJobsGauge.get();
    }

    public int getQueueDepth() {
        return queueDepthGauge.get();
    }

    public double getAverageAttemptLatency() {
        return attemptLatencyTimer.mean(java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    public double getAverageTimeToSuccess() {
        return jobTimeToSuccessTimer.mean(java.util.concurrent.TimeUnit.MILLISECONDS);
    }
}
