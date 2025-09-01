package com.tcrx.dispatcher.integration;

import com.tcrx.dispatcher.config.DispatcherProperties;
import com.tcrx.dispatcher.service.*;
import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.model.RegistrationJobAttempt;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.infrastructure.time.SystemTimeProvider;
import com.tcrx.scheduler.service.DispatchChannel;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@TestPropertySource(properties = {
    "registration.retry.maxAttempts=5",
    "registration.retry.maxDurationMs=10000",
    "registration.retry.intervalMs=0", // No delay for faster tests
    "registration.attempt.timeoutMs=5000"
})
@Transactional
class DispatcherIntegrationTest {
    
    @TestConfiguration
    static class TestConfig {
        @Bean
        @Primary
        public BillingService testBillingService() {
            return new BillingService() {
                private boolean shouldFail = false;
                
                @Override
                public boolean billForSuccess(UUID userId, UUID jobId, int amount) {
                    return !shouldFail;
                }
                
                public void setShouldFail(boolean shouldFail) {
                    this.shouldFail = shouldFail;
                }
            };
        }
    }
    
    @Autowired
    private RegistrationJobRepository jobRepository;
    
    @Autowired
    private RegistrationJobAttemptRepository attemptRepository;
    
    @Autowired
    private DispatchChannel dispatchChannel;
    
    @Autowired
    private BillingService billingService;
    
    private DispatcherService dispatcherService;
    private MockUpstreamRegistrationService mockUpstreamService;
    
    @BeforeEach
    void setUp() {
        mockUpstreamService = new MockUpstreamRegistrationService();
        mockUpstreamService.reset(); // Reset attempt counters
        
        DispatcherProperties properties = new DispatcherProperties(
            new DispatcherProperties.RetryConfig(5, 10000, 0),
            new DispatcherProperties.AttemptConfig(5000)
        );
        
        dispatcherService = new DispatcherService(
            dispatchChannel,
            jobRepository,
            attemptRepository,
            mockUpstreamService,
            new InMemoryJobEventPublisher(),
            billingService,
            new SystemTimeProvider(),
            properties,
            new SimpleMeterRegistry()
        );
        
        // Mock billing to always succeed by default
        // Cast to our test implementation if we need to change behavior
    }
    
    @Test
    void processJob_WithImmediateRetry_SucceedsEventually() {
        // Arrange
        UUID userId = UUID.randomUUID();
        RegistrationJob job = RegistrationJob.create(
            userId, "COURSE123", "PERIOD456", Instant.now().minusSeconds(1),
            "idempotency-key", 5, 10000L
        );
        job = jobRepository.save(job.withStatus(JobStatus.READY));
        final UUID jobId = job.id();
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        await().untilAsserted(() -> {
            RegistrationJob updatedJob = jobRepository.findById(jobId).orElseThrow();
            assertThat(updatedJob.status()).isEqualTo(JobStatus.SUCCEEDED);
            assertThat(updatedJob.billed()).isTrue();
        });
        
        // Check attempts were recorded
        List<RegistrationJobAttempt> attempts = attemptRepository.findByJobIdOrderByAttemptNumberDesc(job.id());
        assertThat(attempts).hasSizeGreaterThanOrEqualTo(1);
        assertThat(attempts.get(0).status()).isEqualTo(RegistrationJobAttempt.AttemptStatus.SUCCESS);
    }
    
    @Test
    void processJob_MaxAttemptsReached_FailsJob() {
        // Arrange - Create a job that will always fail with non-terminal errors
        UUID userId = UUID.randomUUID();
        RegistrationJob job = RegistrationJob.create(
            userId, "ALWAYS_FAIL", "PERIOD456", Instant.now().minusSeconds(1),
            "idempotency-key", 3, 10000L
        );
        job = jobRepository.save(job.withStatus(JobStatus.READY));
        
        // Use a mock service that always fails with retryable errors
        UpstreamRegistrationService alwaysFailService = (userId1, courseSubjectId, periodId, timeoutMs) -> 
            UpstreamRegistrationService.RegistrationResult.failure(500, "SERVER_ERROR", "Always fails", 100);
        
        DispatcherProperties properties = new DispatcherProperties(
            new DispatcherProperties.RetryConfig(3, 10000, 0), // Max 3 attempts
            new DispatcherProperties.AttemptConfig(5000)
        );
        
        DispatcherService testDispatcher = new DispatcherService(
            dispatchChannel,
            jobRepository,
            attemptRepository,
            alwaysFailService,
            new InMemoryJobEventPublisher(),
            billingService,
            new SystemTimeProvider(),
            properties,
            new SimpleMeterRegistry()
        );
        
        // Act
        testDispatcher.processJob(job.id());
        
        // Assert
        RegistrationJob updatedJob = jobRepository.findById(job.id()).orElseThrow();
        assertThat(updatedJob.status()).isEqualTo(JobStatus.FAILED);
        
        List<RegistrationJobAttempt> attempts = attemptRepository.findByJobIdOrderByAttemptNumberDesc(job.id());
        assertThat(attempts).hasSize(3); // Exactly 3 attempts
        assertThat(attempts).allMatch(attempt -> 
            attempt.status() == RegistrationJobAttempt.AttemptStatus.FAILED);
    }
    
    @Test
    void processJob_TerminalFailure_FailsImmediately() {
        // Arrange
        UUID userId = UUID.randomUUID();
        RegistrationJob job = RegistrationJob.create(
            userId, "COURSE123", "PERIOD456", Instant.now().minusSeconds(1),
            "idempotency-key", 5, 10000L
        );
        job = jobRepository.save(job.withStatus(JobStatus.READY));
        
        // Use a mock service that returns terminal failure (4xx)
        UpstreamRegistrationService terminalFailService = (userId1, courseSubjectId, periodId, timeoutMs) -> 
            UpstreamRegistrationService.RegistrationResult.failure(400, "BAD_REQUEST", "Invalid course", 100);
        
        DispatcherService testDispatcher = new DispatcherService(
            dispatchChannel,
            jobRepository,
            attemptRepository,
            terminalFailService,
            new InMemoryJobEventPublisher(),
            billingService,
            new SystemTimeProvider(),
            new DispatcherProperties(
                new DispatcherProperties.RetryConfig(5, 10000, 0),
                new DispatcherProperties.AttemptConfig(5000)
            ),
            new SimpleMeterRegistry()
        );
        
        // Act
        testDispatcher.processJob(job.id());
        
        // Assert
        RegistrationJob updatedJob = jobRepository.findById(job.id()).orElseThrow();
        assertThat(updatedJob.status()).isEqualTo(JobStatus.FAILED);
        
        List<RegistrationJobAttempt> attempts = attemptRepository.findByJobIdOrderByAttemptNumberDesc(job.id());
        assertThat(attempts).hasSize(1); // Only one attempt for terminal failure
        assertThat(attempts.get(0).status()).isEqualTo(RegistrationJobAttempt.AttemptStatus.FAILED);
        assertThat(attempts.get(0).httpStatus()).isEqualTo(400);
    }
    
    @Test
    void processJob_BillingFails_JobSucceedsButUnbilled() {
        // Arrange
        UUID userId = UUID.randomUUID();
        RegistrationJob job = RegistrationJob.create(
            userId, "COURSE123", "PERIOD456", Instant.now().minusSeconds(1),
            "idempotency-key", 5, 10000L
        );
        job = jobRepository.save(job.withStatus(JobStatus.READY));
        
        // Make billing fail for this test
        // This is a simplified approach - in a real scenario we'd use proper mocking
        DispatcherService testDispatcher = new DispatcherService(
            dispatchChannel,
            jobRepository,
            attemptRepository,
            mockUpstreamService,
            new InMemoryJobEventPublisher(),
            (userId1, jobId1, amount) -> false, // Always fail billing
            new SystemTimeProvider(),
            new DispatcherProperties(
                new DispatcherProperties.RetryConfig(5, 10000, 0),
                new DispatcherProperties.AttemptConfig(5000)
            ),
            new SimpleMeterRegistry()
        );
        final UUID jobId = job.id();
        
        // Act
        testDispatcher.processJob(jobId);
        
        // Assert
        await().untilAsserted(() -> {
            RegistrationJob updatedJob = jobRepository.findById(jobId).orElseThrow();
            assertThat(updatedJob.status()).isEqualTo(JobStatus.SUCCEEDED);
            assertThat(updatedJob.billed()).isFalse(); // Should not be marked as billed
        });
    }
}
