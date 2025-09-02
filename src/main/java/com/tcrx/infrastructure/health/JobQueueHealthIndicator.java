package com.tcrx.infrastructure.health;

import com.tcrx.infrastructure.metrics.MetricsService;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Health indicator that monitors job queue health based on metrics.
 * Reports unhealthy if there are too many failed jobs or the queue is backing up.
 */
@Component
public class JobQueueHealthIndicator implements HealthIndicator {

    private final MetricsService metricsService;
    
    // Configurable thresholds
    private static final int MAX_QUEUE_DEPTH_WARNING = 1000;
    private static final int MAX_QUEUE_DEPTH_CRITICAL = 5000;
    private static final double MIN_SUCCESS_RATE_WARNING = 80.0; // 80%
    private static final double MIN_SUCCESS_RATE_CRITICAL = 50.0; // 50%

    public JobQueueHealthIndicator(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @Override
    public Health health() {
        int queueDepth = metricsService.getQueueDepth();
        int activeJobs = metricsService.getActiveJobs();
        double jobsTotal = metricsService.getJobsSubmitted();
        double jobsSucceeded = metricsService.getJobsSucceeded();
        double jobsFailed = metricsService.getJobsFailed();
        
        // Calculate success rate
        double successRate = jobsTotal > 0 ? (jobsSucceeded / jobsTotal) * 100 : 100.0;
        
        Health.Builder healthBuilder = Health.up()
                .withDetail("queueDepth", queueDepth)
                .withDetail("activeJobs", activeJobs)
                .withDetail("totalJobs", (int) jobsTotal)
                .withDetail("successRate", Math.round(successRate * 100.0) / 100.0);

        // Check critical conditions
        if (queueDepth >= MAX_QUEUE_DEPTH_CRITICAL) {
            return healthBuilder
                    .down()
                    .withDetail("reason", "Queue depth critical: " + queueDepth)
                    .build();
        }
        
        if (jobsTotal >= 10 && successRate < MIN_SUCCESS_RATE_CRITICAL) {
            return healthBuilder
                    .down()
                    .withDetail("reason", "Job success rate critical: " + successRate + "%")
                    .build();
        }

        // Check warning conditions
        if (queueDepth >= MAX_QUEUE_DEPTH_WARNING) {
            return healthBuilder
                    .outOfService()
                    .withDetail("warning", "Queue depth high: " + queueDepth)
                    .build();
        }
        
        if (jobsTotal >= 10 && successRate < MIN_SUCCESS_RATE_WARNING) {
            return healthBuilder
                    .outOfService()
                    .withDetail("warning", "Job success rate low: " + successRate + "%")
                    .build();
        }

        return healthBuilder
                .withDetail("status", "All job queue metrics are healthy")
                .build();
    }
}
