package com.tcrx.dispatcher.service;

import com.tcrx.dispatcher.config.DispatcherProperties;
import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.model.RegistrationJobAttempt;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.infrastructure.metrics.MetricsService;
import com.tcrx.scheduler.service.DispatchChannel;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DispatcherServiceTest {
    
    @Mock
    private DispatchChannel dispatchChannel;
    @Mock
    private RegistrationJobRepository jobRepository;
    @Mock
    private RegistrationJobAttemptRepository attemptRepository;
    @Mock
    private UpstreamRegistrationService upstreamService;
    @Mock
    private JobEventPublisher eventPublisher;
    @Mock
    private BillingService billingService;
    @Mock
    private TimeProvider timeProvider;
    
    private DispatcherService dispatcherService;
    private DispatcherProperties properties;
    private SimpleMeterRegistry meterRegistry;
    
    @BeforeEach
    void setUp() {
        properties = new DispatcherProperties(
            new DispatcherProperties.RetryConfig(3, 10000, 100),
            new DispatcherProperties.AttemptConfig(5000)
        );
        meterRegistry = new SimpleMeterRegistry();
        
        dispatcherService = new DispatcherService(
            dispatchChannel,
            jobRepository,
            attemptRepository,
            upstreamService,
            eventPublisher,
            billingService,
            timeProvider,
            properties,
            new MetricsService(meterRegistry)
        );
    }
    
    @Test
    void processJob_SuccessfulTransition_ProcessesJob() {
        // Arrange
        UUID jobId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        
        RegistrationJob job = new RegistrationJob(
            jobId, userId, "COURSE123", "PERIOD456", now, JobStatus.READY, 
            "idempotency-key", 3, 10000L, now, now, null, null, false
        );
        
        when(timeProvider.now()).thenReturn(now);
        when(jobRepository.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(1);
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(attemptRepository.save(any(RegistrationJobAttempt.class)))
            .thenAnswer(invocation -> {
                RegistrationJobAttempt attempt = invocation.getArgument(0);
                return new RegistrationJobAttempt(1L, attempt.jobId(), attempt.attemptNumber(),
                    now, attempt.endedAt(), attempt.status(), attempt.httpStatus(),
                    attempt.errorCode(), attempt.latencyMs(), attempt.message());
            });
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.success(100));
        when(jobRepository.markSucceededIfNot(jobId, now)).thenReturn(1);
        when(billingService.billForSuccess(userId, jobId, 1)).thenReturn(true);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(jobRepository).transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now);
        verify(eventPublisher).publishAttemptStarted(jobId, userId, 1);
        verify(eventPublisher).publishAttemptCompleted(jobId, userId, 1, true, "Registration successful");
        verify(eventPublisher).publishJobSucceeded(jobId, userId, 1);
        verify(billingService).billForSuccess(userId, jobId, 1);
        verify(jobRepository).markBilled(jobId, now);
    }
    
    @Test
    void processJob_JobAlreadyTaken_SkipsProcessing() {
        // Arrange
        UUID jobId = UUID.randomUUID();
        Instant now = Instant.now();
        
        when(timeProvider.now()).thenReturn(now);
        when(jobRepository.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(0);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(jobRepository).transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now);
        verify(jobRepository, never()).findById(any());
        verify(eventPublisher, never()).publishAttemptStarted(any(), any(), anyInt());
    }
    
    @Test
    void executeRetryLoop_MaxAttemptsReached_FailsJob() {
        // Arrange
        UUID jobId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        
        RegistrationJob job = new RegistrationJob(
            jobId, userId, "COURSE123", "PERIOD456", now, JobStatus.IN_PROGRESS,
            "idempotency-key", 3, 10000L, now, now, null, null, false
        );
        
        when(timeProvider.now()).thenReturn(now);
        when(attemptRepository.save(any(RegistrationJobAttempt.class)))
            .thenAnswer(invocation -> {
                RegistrationJobAttempt attempt = invocation.getArgument(0);
                return new RegistrationJobAttempt(1L, attempt.jobId(), attempt.attemptNumber(),
                    now, attempt.endedAt(), attempt.status(), attempt.httpStatus(),
                    attempt.errorCode(), attempt.latencyMs(), attempt.message());
            });
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(500, "SERVER_ERROR", "Server error", 100));
        when(jobRepository.markFailed(jobId, now)).thenReturn(1);
        
        // Mock the processJob method to call executeRetryLoop directly
        when(jobRepository.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(1);
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(eventPublisher, times(3)).publishAttemptStarted(eq(jobId), eq(userId), anyInt());
        verify(eventPublisher, times(3)).publishAttemptCompleted(eq(jobId), eq(userId), anyInt(), eq(false), any());
        verify(eventPublisher).publishJobFailed(jobId, userId, 3, "Maximum attempts reached");
        verify(jobRepository).markFailed(jobId, now);
    }
    
    @Test
    void executeRetryLoop_TerminalFailure_FailsJobImmediately() {
        // Arrange
        UUID jobId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        
        RegistrationJob job = new RegistrationJob(
            jobId, userId, "COURSE123", "PERIOD456", now, JobStatus.IN_PROGRESS,
            "idempotency-key", 3, 10000L, now, now, null, null, false
        );
        
        when(timeProvider.now()).thenReturn(now);
        when(attemptRepository.save(any(RegistrationJobAttempt.class)))
            .thenAnswer(invocation -> {
                RegistrationJobAttempt attempt = invocation.getArgument(0);
                return new RegistrationJobAttempt(1L, attempt.jobId(), attempt.attemptNumber(),
                    now, attempt.endedAt(), attempt.status(), attempt.httpStatus(),
                    attempt.errorCode(), attempt.latencyMs(), attempt.message());
            });
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(400, "BAD_REQUEST", "Invalid request", 100));
        when(jobRepository.markFailed(jobId, now)).thenReturn(1);
        
        when(jobRepository.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(1);
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(eventPublisher, times(1)).publishAttemptStarted(jobId, userId, 1);
        verify(eventPublisher, times(1)).publishAttemptCompleted(jobId, userId, 1, false, "Invalid request");
        verify(eventPublisher).publishJobFailed(jobId, userId, 1, "Terminal failure: Invalid request");
        verify(jobRepository).markFailed(jobId, now);
    }
    
    @Test
    void executeRetryLoop_EventualSuccess_SucceedsAfterRetries() {
        // Arrange
        UUID jobId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        
        RegistrationJob job = new RegistrationJob(
            jobId, userId, "COURSE123", "PERIOD456", now, JobStatus.IN_PROGRESS,
            "idempotency-key", 3, 10000L, now, now, null, null, false
        );
        
        when(timeProvider.now()).thenReturn(now);
        when(attemptRepository.save(any(RegistrationJobAttempt.class)))
            .thenAnswer(invocation -> {
                RegistrationJobAttempt attempt = invocation.getArgument(0);
                return new RegistrationJobAttempt(1L, attempt.jobId(), attempt.attemptNumber(),
                    now, attempt.endedAt(), attempt.status(), attempt.httpStatus(),
                    attempt.errorCode(), attempt.latencyMs(), attempt.message());
            });
        
        // First two attempts fail, third succeeds
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(500, "SERVER_ERROR", "Server error", 100))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(503, "UNAVAILABLE", "Service unavailable", 100))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.success(100));
        
        when(jobRepository.markSucceededIfNot(jobId, now)).thenReturn(1);
        when(billingService.billForSuccess(userId, jobId, 1)).thenReturn(true);
        
        when(jobRepository.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(1);
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(eventPublisher, times(3)).publishAttemptStarted(eq(jobId), eq(userId), anyInt());
        verify(eventPublisher, times(2)).publishAttemptCompleted(eq(jobId), eq(userId), anyInt(), eq(false), any());
        verify(eventPublisher, times(1)).publishAttemptCompleted(jobId, userId, 3, true, "Registration successful");
        verify(eventPublisher).publishJobSucceeded(jobId, userId, 3);
        verify(jobRepository).markSucceededIfNot(jobId, now);
        verify(billingService).billForSuccess(userId, jobId, 1);
    }
    
    @Test
    void executeRetryLoop_BillingFails_JobSucceedsButUnbilled() {
        // Arrange
        UUID jobId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        
        RegistrationJob job = new RegistrationJob(
            jobId, userId, "COURSE123", "PERIOD456", now, JobStatus.IN_PROGRESS,
            "idempotency-key", 3, 10000L, now, now, null, null, false
        );
        
        when(timeProvider.now()).thenReturn(now);
        when(attemptRepository.save(any(RegistrationJobAttempt.class)))
            .thenAnswer(invocation -> {
                RegistrationJobAttempt attempt = invocation.getArgument(0);
                return new RegistrationJobAttempt(1L, attempt.jobId(), attempt.attemptNumber(),
                    now, attempt.endedAt(), attempt.status(), attempt.httpStatus(),
                    attempt.errorCode(), attempt.latencyMs(), attempt.message());
            });
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.success(100));
        when(jobRepository.markSucceededIfNot(jobId, now)).thenReturn(1);
        when(billingService.billForSuccess(userId, jobId, 1)).thenReturn(false); // Billing fails
        
        when(jobRepository.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(1);
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(jobRepository).markSucceededIfNot(jobId, now);
        verify(billingService).billForSuccess(userId, jobId, 1);
        verify(jobRepository, never()).markBilled(any(), any()); // Should not mark as billed
        verify(eventPublisher).publishJobSucceeded(jobId, userId, 1);
    }
}
