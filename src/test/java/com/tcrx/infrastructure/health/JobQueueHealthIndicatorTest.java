package com.tcrx.infrastructure.health;

import com.tcrx.infrastructure.metrics.MetricsService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

import static org.assertj.core.api.Assertions.assertThat;

class JobQueueHealthIndicatorTest {

    private MetricsService metricsService;
    private JobQueueHealthIndicator healthIndicator;

    @BeforeEach
    void setUp() {
        metricsService = new MetricsService(new SimpleMeterRegistry());
        healthIndicator = new JobQueueHealthIndicator(metricsService);
    }

    @Test
    void shouldReportHealthyWithNormalMetrics() {
        // Given - normal metrics
        metricsService.recordJobSubmitted();
        metricsService.recordJobSubmitted();
        metricsService.recordJobSucceeded();
        metricsService.recordJobSucceeded();
        metricsService.updateQueueDepth(10);

        // When
        Health health = healthIndicator.health();

        // Then
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsKey("queueDepth");
        assertThat(health.getDetails()).containsKey("successRate");
    }

    @Test
    void shouldReportCriticalWhenQueueDepthIsTooHigh() {
        // Given - critical queue depth
        metricsService.updateQueueDepth(6000); // Above critical threshold

        // When
        Health health = healthIndicator.health();

        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsKey("reason");
        assertThat(health.getDetails().get("reason").toString()).contains("Queue depth critical");
    }

    @Test
    void shouldReportCriticalWhenSuccessRateIsTooLow() {
        // Given - very low success rate
        for (int i = 0; i < 20; i++) {
            metricsService.recordJobSubmitted();
        }
        for (int i = 0; i < 5; i++) {
            metricsService.recordJobSucceeded();
        }

        // When
        Health health = healthIndicator.health();

        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsKey("reason");
        assertThat(health.getDetails().get("reason").toString()).contains("success rate critical");
    }

    @Test
    void shouldReportWarningWhenQueueDepthIsHigh() {
        // Given - high but not critical queue depth
        metricsService.updateQueueDepth(1500); // Above warning, below critical

        // When
        Health health = healthIndicator.health();

        // Then
        assertThat(health.getStatus()).isEqualTo(Status.OUT_OF_SERVICE);
        assertThat(health.getDetails()).containsKey("warning");
        assertThat(health.getDetails().get("warning").toString()).contains("Queue depth high");
    }

    @Test
    void shouldReportWarningWhenSuccessRateIsLow() {
        // Given - low but not critical success rate
        for (int i = 0; i < 20; i++) {
            metricsService.recordJobSubmitted();
        }
        for (int i = 0; i < 15; i++) {
            metricsService.recordJobSucceeded();
        }

        // When
        Health health = healthIndicator.health();

        // Then
        assertThat(health.getStatus()).isEqualTo(Status.OUT_OF_SERVICE);
        assertThat(health.getDetails()).containsKey("warning");
        assertThat(health.getDetails().get("warning").toString()).contains("success rate low");
    }

    @Test
    void shouldIgnoreSuccessRateForFewJobs() {
        // Given - very few jobs with low success rate
        metricsService.recordJobSubmitted();
        metricsService.recordJobSubmitted();
        // No successes, but only 2 jobs total

        // When
        Health health = healthIndicator.health();

        // Then - should still be healthy because we ignore success rate for < 10 jobs
        assertThat(health.getStatus()).isEqualTo(Status.UP);
    }
}
