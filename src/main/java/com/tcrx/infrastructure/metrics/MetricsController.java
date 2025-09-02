package com.tcrx.infrastructure.metrics;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for exposing application metrics summary.
 * Requires authentication to access.
 */
@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    /**
     * Get a summary of application metrics.
     * 
     * @return aggregated metrics summary
     */
    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<MetricsSummary> getMetricsSummary() {
        
        // Job metrics
        double jobsSubmitted = metricsService.getJobsSubmitted();
        double jobsSucceeded = metricsService.getJobsSucceeded();
        double jobsFailed = metricsService.getJobsFailed();
        int activeJobs = metricsService.getActiveJobs();
        double jobSuccessRate = jobsSubmitted > 0 ? (jobsSucceeded / jobsSubmitted) * 100 : 0.0;
        double avgTimeToSuccess = metricsService.getAverageTimeToSuccess();
        
        var jobMetrics = new MetricsSummary.JobMetrics(
                jobsSubmitted,
                jobsSucceeded,
                jobsFailed,
                activeJobs,
                Math.round(jobSuccessRate * 100.0) / 100.0, // Round to 2 decimal places
                Math.round(avgTimeToSuccess * 100.0) / 100.0
        );
        
        // Attempt metrics
        double attemptsTotal = metricsService.getAttemptsTotal();
        double attemptsSuccess = metricsService.getAttemptsSuccess();
        double attemptsFailure = metricsService.getAttemptsFailure();
        double attemptSuccessRate = attemptsTotal > 0 ? (attemptsSuccess / attemptsTotal) * 100 : 0.0;
        double avgAttemptLatency = metricsService.getAverageAttemptLatency();
        
        var attemptMetrics = new MetricsSummary.AttemptMetrics(
                attemptsTotal,
                attemptsSuccess,
                attemptsFailure,
                Math.round(attemptSuccessRate * 100.0) / 100.0,
                Math.round(avgAttemptLatency * 100.0) / 100.0
        );
        
        // Queue metrics
        int queueDepth = metricsService.getQueueDepth();
        var queueMetrics = new MetricsSummary.QueueMetrics(queueDepth);
        
        var summary = new MetricsSummary(jobMetrics, attemptMetrics, queueMetrics);
        
        return ResponseEntity.ok(summary);
    }
}
