package com.tcrx.infrastructure.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class MetricsServiceTest {

    private MetricsService metricsService;
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        metricsService = new MetricsService(meterRegistry);
    }

    @Test
    void shouldRecordJobMetrics() {
        // When
        metricsService.recordJobSubmitted();
        metricsService.recordJobSubmitted();
        metricsService.recordJobSucceeded();

        // Then
        assertThat(metricsService.getJobsSubmitted()).isEqualTo(2.0);
        assertThat(metricsService.getJobsSucceeded()).isEqualTo(1.0);
        assertThat(metricsService.getJobsFailed()).isEqualTo(0.0);
    }

    @Test
    void shouldRecordAttemptMetrics() {
        // Given
        Duration latency = Duration.ofMillis(500);

        // When
        metricsService.recordAttemptStarted();
        metricsService.recordAttemptStarted();
        metricsService.recordAttemptSuccess(latency);
        metricsService.recordAttemptFailure(latency);

        // Then
        assertThat(metricsService.getAttemptsTotal()).isEqualTo(2.0);
        assertThat(metricsService.getAttemptsSuccess()).isEqualTo(1.0);
        assertThat(metricsService.getAttemptsFailure()).isEqualTo(1.0);
    }

    @Test
    void shouldManageActiveJobsGauge() {
        // When
        metricsService.incrementActiveJobs();
        metricsService.incrementActiveJobs();
        metricsService.decrementActiveJobs();

        // Then
        assertThat(metricsService.getActiveJobs()).isEqualTo(1);
    }

    @Test
    void shouldManageQueueDepthGauge() {
        // When
        metricsService.updateQueueDepth(5);
        metricsService.incrementQueueDepth();
        metricsService.decrementQueueDepth();

        // Then
        assertThat(metricsService.getQueueDepth()).isEqualTo(5);
    }

    @Test
    void shouldRecordJobTimeToSuccess() {
        // Given
        Duration timeToSuccess = Duration.ofSeconds(10);

        // When
        metricsService.recordJobTimeToSuccess(timeToSuccess);

        // Then
        assertThat(metricsService.getAverageTimeToSuccess()).isGreaterThan(0.0);
    }

    @Test
    void shouldRecordAttemptLatency() {
        // Given
        Duration latency = Duration.ofMillis(250);

        // When
        metricsService.recordAttemptSuccess(latency);
        metricsService.recordAttemptFailure(latency);

        // Then
        assertThat(metricsService.getAverageAttemptLatency()).isGreaterThan(0.0);
    }
}
