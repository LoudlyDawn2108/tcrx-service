package com.tcrx.recovery.service;

import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.MaintenancePurgeLog;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.repository.MaintenancePurgeLogRepository;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.recovery.config.RecoveryProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecoveryServiceTest {

    @Mock
    private RegistrationJobRepository jobRepository;
    
    @Mock
    private RegistrationJobAttemptRepository attemptRepository;
    
    @Mock
    private MaintenancePurgeLogRepository purgeLogRepository;
    
    @Mock
    private TimeProvider timeProvider;
    
    private RecoveryProperties recoveryProperties;
    private MeterRegistry meterRegistry;
    private RecoveryService recoveryService;
    
    private final Instant fixedTime = Instant.parse("2025-09-01T10:00:00Z");
    
    @BeforeEach
    void setUp() {
        recoveryProperties = new RecoveryProperties(60000L, false, 1000);
        meterRegistry = new SimpleMeterRegistry();
        
        recoveryService = new RecoveryService(
            jobRepository,
            attemptRepository,
            purgeLogRepository,
            timeProvider,
            recoveryProperties,
            meterRegistry
        );
        
        when(timeProvider.now()).thenReturn(fixedTime);
    }
    
    @Test
    void performStartupRecovery_NoStaleJobs_LogsNoAction() {
        // Given
        when(jobRepository.findStaleInProgressJobs(any(Instant.class)))
            .thenReturn(List.of());
        
        // When
        recoveryService.performStartupRecovery();
        
        // Then
        verify(jobRepository, never()).markJobsReady(anyList(), any(Instant.class));
        verifyNoInteractions(purgeLogRepository);
    }
    
    @Test
    void performStartupRecovery_WithStaleJobs_MarksThemReady() {
        // Given
        UUID jobId1 = UUID.randomUUID();
        UUID jobId2 = UUID.randomUUID();
        
        RegistrationJob staleJob1 = createStaleJob(jobId1);
        RegistrationJob staleJob2 = createStaleJob(jobId2);
        
        when(jobRepository.findStaleInProgressJobs(any(Instant.class)))
            .thenReturn(List.of(staleJob1, staleJob2));
        when(jobRepository.markJobsReady(anyList(), any(Instant.class)))
            .thenReturn(2);
        
        // When
        recoveryService.performStartupRecovery();
        
        // Then
        verify(jobRepository).markJobsReady(List.of(jobId1, jobId2), fixedTime);
        
        // Verify metrics
        Counter jobsRequeuedCounter = meterRegistry.find("tcrx.recovery.jobs.requeued").counter();
        assert jobsRequeuedCounter != null;
        assert jobsRequeuedCounter.count() == 2.0;
    }
    
    @Test
    void purgeOldAttempts_WithOldAttempts_PurgesAndLogs() {
        // Given
        when(attemptRepository.deleteOlderThan(any(Instant.class)))
            .thenReturn(50);
        
        // When
        recoveryService.purgeOldAttempts();
        
        // Then
        verify(attemptRepository).deleteOlderThan(any(Instant.class));
        verify(purgeLogRepository).save(any(MaintenancePurgeLog.class));
        
        // Verify metrics
        Counter attemptsRemovedCounter = meterRegistry.find("tcrx.purge.attempts.removed").counter();
        assert attemptsRemovedCounter != null;
        assert attemptsRemovedCounter.count() == 50.0;
    }
    
    @Test
    void purgeOldAttempts_NoOldAttempts_DoesNotLog() {
        // Given
        when(attemptRepository.deleteOlderThan(any(Instant.class)))
            .thenReturn(0);
        
        // When
        recoveryService.purgeOldAttempts();
        
        // Then
        verify(attemptRepository).deleteOlderThan(any(Instant.class));
        verifyNoInteractions(purgeLogRepository);
    }
    
    @Test
    void getStaleJobs_ReturnsStaleJobs() {
        // Given
        RegistrationJob staleJob = createStaleJob(UUID.randomUUID());
        when(jobRepository.findStaleInProgressJobs(any(Instant.class)))
            .thenReturn(List.of(staleJob));
        
        // When
        List<RegistrationJob> result = recoveryService.getStaleJobs();
        
        // Then
        assert result.size() == 1;
        assert result.get(0).equals(staleJob);
    }
    
    @Test
    void previewPurgeCount_ReturnsCount() {
        // Given
        when(attemptRepository.countByStartedAtBefore(any(Instant.class)))
            .thenReturn(25L);
        
        // When
        long result = recoveryService.previewPurgeCount();
        
        // Then
        assert result == 25L;
    }
    
    private RegistrationJob createStaleJob(UUID jobId) {
        return new RegistrationJob(
            jobId,
            UUID.randomUUID(),
            "CS101",
            "2025-1",
            fixedTime.plusSeconds(3600),
            JobStatus.IN_PROGRESS,
            "key-" + jobId,
            100,
            30000L,
            fixedTime.minusSeconds(7200),
            fixedTime.minusSeconds(3600),
            null,
            fixedTime.minusSeconds(3600), // stale last_attempt_at
            false
        );
    }
}
