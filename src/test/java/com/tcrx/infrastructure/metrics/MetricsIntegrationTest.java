package com.tcrx.infrastructure.metrics;

import com.tcrx.TcrxApplication;
import com.tcrx.auth.service.AuthService;
import com.tcrx.domain.repository.UserRepository;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.jobs.dto.CreateJobRequest;
import com.tcrx.jobs.service.JobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = TcrxApplication.class)
@Testcontainers
@ActiveProfiles("test")
@Transactional
class MetricsIntegrationTest {

    @Autowired
    private JobService jobService;

    @Autowired
    private AuthService authService;

    @Autowired
    private MetricsService metricsService;

    @Autowired
    private TimeProvider timeProvider;

    @Autowired
    private UserRepository userRepository;

    private UUID userId;

    @BeforeEach
    void setUp() {
        // Create a test user and get their ID
        var signupRequest = new com.tcrx.auth.dto.SignupRequest(
                "test@example.com",
                "password123", 
                "Test User"
        );
        var authResponse = authService.signup(signupRequest);
        
        // Get the user ID by looking up the user by username
        var user = userRepository.findByUsername("test@example.com").orElseThrow();
        userId = user.getId();
    }

    @Test
    void shouldRecordMetricsWhenJobIsCreated() {
        // Given - record initial metrics
        double initialJobsSubmitted = metricsService.getJobsSubmitted();
        int initialQueueDepth = metricsService.getQueueDepth();

        // When - create a job
        var createJobRequest = new CreateJobRequest(
                "CS101", // Shorter course subject ID
                "2024-1", // Shorter period ID
                timeProvider.now().plusSeconds(60), // Future start time -> PENDING status
                "test-key-" + UUID.randomUUID(),
                null,
                null
        );

        jobService.createJob(userId, createJobRequest);

        // Then - verify metrics were recorded
        assertThat(metricsService.getJobsSubmitted()).isEqualTo(initialJobsSubmitted + 1);
        // Queue depth shouldn't change for PENDING jobs (only READY jobs affect queue)
        assertThat(metricsService.getQueueDepth()).isEqualTo(initialQueueDepth);
    }

    @Test
    void shouldRecordQueueDepthForReadyJobs() {
        // Given - record initial metrics
        double initialJobsSubmitted = metricsService.getJobsSubmitted();
        int initialQueueDepth = metricsService.getQueueDepth();

        // When - create a job that's ready immediately
        var createJobRequest = new CreateJobRequest(
                "CS102", // Shorter course subject ID
                "2024-2", // Shorter period ID
                timeProvider.now(), // Current time -> READY status
                "test-key-ready-" + UUID.randomUUID(),
                null,
                null
        );

        jobService.createJob(userId, createJobRequest);

        // Then - verify metrics were recorded
        assertThat(metricsService.getJobsSubmitted()).isEqualTo(initialJobsSubmitted + 1);
        assertThat(metricsService.getQueueDepth()).isEqualTo(initialQueueDepth + 1);
    }

    @Test
    void shouldNotIncrementMetricsForDuplicateIdempotencyKey() {
        // Given - record initial metrics
        double initialJobsSubmitted = metricsService.getJobsSubmitted();
        String idempotencyKey = "duplicate-test-" + UUID.randomUUID();

        var createJobRequest = new CreateJobRequest(
                "CS103", // Shorter course subject ID
                "2024-3", // Shorter period ID
                timeProvider.now(),
                idempotencyKey,
                null,
                null
        );

        // When - create the same job twice
        jobService.createJob(userId, createJobRequest);
        jobService.createJob(userId, createJobRequest); // Duplicate

        // Then - metrics should only increment once
        assertThat(metricsService.getJobsSubmitted()).isEqualTo(initialJobsSubmitted + 1);
    }
}
