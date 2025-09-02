package com.tcrx.dispatcher.service;

import com.tcrx.dispatcher.config.DispatcherProperties;
import com.tcrx.events.api.EventPublisher;
import com.tcrx.events.dto.JobSucceededEvent;
import com.tcrx.events.dto.JobStatusUpdateEvent;
import com.tcrx.infrastructure.api.TimeService;
import com.tcrx.infrastructure.api.MetricsCollector;
import com.tcrx.jobs.api.JobService;
import com.tcrx.jobs.model.JobStatus;
import com.tcrx.jobs.model.RegistrationJob;
import com.tcrx.jobs.model.RegistrationJobAttempt;
import com.tcrx.scheduler.service.DispatchChannel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DispatcherServiceTest {
    
    @Mock
    private DispatchChannel dispatchChannel;
    @Mock
    private JobService jobService;
    @Mock
    private UpstreamRegistrationService upstreamService;
    @Mock
    private EventPublisher eventPublisher;
    @Mock
    private BillingService billingService;
    @Mock
    private TimeService timeService;
    @Mock
    private MetricsCollector metricsCollector;
    
    private DispatcherService dispatcherService;
    private DispatcherProperties properties;
    
    @BeforeEach
    void setUp() {
        properties = new DispatcherProperties(
            new DispatcherProperties.RetryConfig(3, 10000, 100),
            new DispatcherProperties.AttemptConfig(5000)
        );
        
        dispatcherService = new DispatcherService(
            dispatchChannel,
            jobService,
            upstreamService,
            eventPublisher,
            billingService,
            timeService,
            properties,
            metricsCollector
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
        
        RegistrationJobAttempt attempt = new RegistrationJobAttempt(1L, jobId, 1, now, null, 
            RegistrationJobAttempt.AttemptStatus.IN_PROGRESS, null, null, null, null);
        
        when(timeService.now()).thenReturn(now);
        when(jobService.transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(true);
        when(jobService.findJobById(jobId)).thenReturn(job);
        when(jobService.createAttempt(jobId, 1)).thenReturn(attempt);
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.success(100));
        when(jobService.markJobSucceeded(jobId, now)).thenReturn(true);
        when(billingService.billForSuccess(userId, jobId, 1)).thenReturn(true);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(jobService).transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now);
        verify(eventPublisher).publishJobStatusUpdate(any(JobStatusUpdateEvent.class));
        verify(eventPublisher, times(2)).publishJobStatusUpdate(any(JobStatusUpdateEvent.class)); // attempt started + completed
        verify(eventPublisher).publishJobSucceeded(any(JobSucceededEvent.class));
        verify(billingService).billForSuccess(userId, jobId, 1);
        verify(jobService).markJobBilled(jobId, now);
    }
    
    @Test
    void processJob_JobAlreadyTaken_SkipsProcessing() {
        // Arrange
        UUID jobId = UUID.randomUUID();
        Instant now = Instant.now();
        
        when(timeService.now()).thenReturn(now);
        when(jobService.transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(false);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(jobService).transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now);
        verify(jobService, never()).findJobById(any());
        verify(eventPublisher, never()).publishJobStatusUpdate(any());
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
        
        RegistrationJobAttempt attempt = new RegistrationJobAttempt(1L, jobId, 1, now, null, 
            RegistrationJobAttempt.AttemptStatus.IN_PROGRESS, null, null, null, null);
        
        when(timeService.now()).thenReturn(now);
        when(jobService.createAttempt(eq(jobId), anyInt())).thenReturn(attempt);
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(500, "SERVER_ERROR", "Server error", 100));
        when(jobService.markJobFailed(jobId, now)).thenReturn(true);
        
        // Mock the processJob method to call executeRetryLoop directly
        when(jobService.transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(true);
        when(jobService.findJobById(jobId)).thenReturn(job);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(eventPublisher, times(3)).publishJobStatusUpdate(any(JobStatusUpdateEvent.class));
        verify(jobService).markJobFailed(jobId, now);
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
        
        RegistrationJobAttempt attempt = new RegistrationJobAttempt(1L, jobId, 1, now, null, 
            RegistrationJobAttempt.AttemptStatus.IN_PROGRESS, null, null, null, null);
        
        when(timeService.now()).thenReturn(now);
        when(jobService.createAttempt(jobId, 1)).thenReturn(attempt);
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(400, "BAD_REQUEST", "Invalid request", 100));
        when(jobService.markJobFailed(jobId, now)).thenReturn(true);
        
        when(jobService.transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(true);
        when(jobService.findJobById(jobId)).thenReturn(job);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(eventPublisher, times(2)).publishJobStatusUpdate(any(JobStatusUpdateEvent.class)); // attempt started + failed
        verify(jobService).markJobFailed(jobId, now);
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
        
        RegistrationJobAttempt attempt = new RegistrationJobAttempt(1L, jobId, 1, now, null, 
            RegistrationJobAttempt.AttemptStatus.IN_PROGRESS, null, null, null, null);
        
        when(timeService.now()).thenReturn(now);
        when(jobService.createAttempt(eq(jobId), anyInt())).thenReturn(attempt);
        
        // First two attempts fail, third succeeds
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(500, "SERVER_ERROR", "Server error", 100))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.failure(503, "UNAVAILABLE", "Service unavailable", 100))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.success(100));
        
        when(jobService.markJobSucceeded(jobId, now)).thenReturn(true);
        when(billingService.billForSuccess(userId, jobId, 1)).thenReturn(true);
        
        when(jobService.transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(true);
        when(jobService.findJobById(jobId)).thenReturn(job);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(eventPublisher, atLeast(3)).publishJobStatusUpdate(any(JobStatusUpdateEvent.class));
        verify(eventPublisher).publishJobSucceeded(any(JobSucceededEvent.class));
        verify(jobService).markJobSucceeded(jobId, now);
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
        
        RegistrationJobAttempt attempt = new RegistrationJobAttempt(1L, jobId, 1, now, null, 
            RegistrationJobAttempt.AttemptStatus.IN_PROGRESS, null, null, null, null);
        
        when(timeService.now()).thenReturn(now);
        when(jobService.createAttempt(jobId, 1)).thenReturn(attempt);
        when(upstreamService.register(any(), any(), any(), anyLong()))
            .thenReturn(UpstreamRegistrationService.RegistrationResult.success(100));
        when(jobService.markJobSucceeded(jobId, now)).thenReturn(true);
        when(billingService.billForSuccess(userId, jobId, 1)).thenReturn(false); // Billing fails
        
        when(jobService.transitionJobStatus(jobId, JobStatus.READY, JobStatus.IN_PROGRESS, now)).thenReturn(true);
        when(jobService.findJobById(jobId)).thenReturn(job);
        
        // Act
        dispatcherService.processJob(jobId);
        
        // Assert
        verify(jobService).markJobSucceeded(jobId, now);
        verify(billingService).billForSuccess(userId, jobId, 1);
        verify(jobService, never()).markJobBilled(any(), any()); // Should not mark as billed
        verify(eventPublisher).publishJobSucceeded(any(JobSucceededEvent.class));
    }
}
