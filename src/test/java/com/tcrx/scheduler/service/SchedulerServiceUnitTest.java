package com.tcrx.scheduler.service;

import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.infrastructure.time.FakeTimeProvider;
import com.tcrx.jobs.service.JobService;
import com.tcrx.scheduler.config.SchedulerProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SchedulerServiceUnitTest {

    @Mock
    private JobService jobService;
    
    @Mock
    private AdvisoryLockService lockService;
    
    private DispatchChannel dispatchChannel;
    private FakeTimeProvider timeProvider;
    private SchedulerService schedulerService;
    private SchedulerProperties properties;

    @BeforeEach
    void setUp() {
        dispatchChannel = new DispatchChannel();
        timeProvider = new FakeTimeProvider();
        properties = new SchedulerProperties(600, 1000, 500);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        
        schedulerService = new SchedulerService(
            properties,
            jobService,
            lockService,
            dispatchChannel,
            timeProvider,
            meterRegistry
        );
    }

    @Test
    void shouldPromoteJobsWhenLockAcquired() {
        // Setup
        Instant now = timeProvider.now();
        UUID jobId = UUID.randomUUID();
        RegistrationJob pendingJob = createPendingJob(jobId, now.plusSeconds(30));
        
        when(lockService.tryAcquireSchedulerLock()).thenReturn(true);
        when(lockService.releaseSchedulerLock()).thenReturn(true);
        when(jobService.selectPendingWithinHorizon(any(Instant.class)))
            .thenReturn(Arrays.asList(pendingJob));
        when(jobService.markReady(jobId)).thenReturn(true);
        
        // Manually invoke promotion cycle
        schedulerService.runPromotionCycle();
        
        // Verify
        verify(lockService).tryAcquireSchedulerLock();
        verify(jobService).selectPendingWithinHorizon(now.plusSeconds(600));
        verify(jobService).markReady(jobId);
        verify(lockService).releaseSchedulerLock();
        
        // Check heap contains job
        assertThat(schedulerService.getHeapSize()).isEqualTo(1);
    }
    
    @Test
    void shouldSkipPromotionWhenLockNotAcquired() {
        // Setup
        when(lockService.tryAcquireSchedulerLock()).thenReturn(false);
        
        // Manually invoke promotion cycle
        schedulerService.runPromotionCycle();
        
        // Verify
        verify(lockService).tryAcquireSchedulerLock();
        verify(jobService, never()).selectPendingWithinHorizon(any(Instant.class));
        verify(lockService, never()).releaseSchedulerLock();
        
        assertThat(schedulerService.getHeapSize()).isEqualTo(0);
    }
    
    @Test
    void shouldHandleEmptyJobList() {
        // Setup
        when(lockService.tryAcquireSchedulerLock()).thenReturn(true);
        when(lockService.releaseSchedulerLock()).thenReturn(true);
        when(jobService.selectPendingWithinHorizon(any(Instant.class)))
            .thenReturn(Collections.emptyList());
        
        // Manually invoke promotion cycle
        schedulerService.runPromotionCycle();
        
        // Verify
        verify(lockService).tryAcquireSchedulerLock();
        verify(jobService).selectPendingWithinHorizon(any(Instant.class));
        verify(jobService, never()).markReady(any(UUID.class));
        verify(lockService).releaseSchedulerLock();
        
        assertThat(schedulerService.getHeapSize()).isEqualTo(0);
    }
    
    @Test
    void shouldHandleMarkReadyFailure() {
        // Setup
        Instant now = timeProvider.now();
        UUID jobId = UUID.randomUUID();
        RegistrationJob pendingJob = createPendingJob(jobId, now.plusSeconds(30));
        
        when(lockService.tryAcquireSchedulerLock()).thenReturn(true);
        when(lockService.releaseSchedulerLock()).thenReturn(true);
        when(jobService.selectPendingWithinHorizon(any(Instant.class)))
            .thenReturn(Arrays.asList(pendingJob));
        when(jobService.markReady(jobId)).thenReturn(false); // Already marked by another process
        
        // Manually invoke promotion cycle
        schedulerService.runPromotionCycle();
        
        // Verify
        verify(jobService).markReady(jobId);
        
        // Should not add to heap if marking ready failed
        assertThat(schedulerService.getHeapSize()).isEqualTo(0);
    }
    
    @Test
    void shouldAddJobToHeapWhenPromoted() {
        // Setup
        Instant now = timeProvider.now();
        UUID jobId = UUID.randomUUID();
        
        // Add job to heap manually (simulating promotion)
        schedulerService.addJobToHeap(jobId, now.plusSeconds(1));
        
        // Job should be in heap
        assertThat(schedulerService.getHeapSize()).isEqualTo(1);
    }
    
    @Test
    void shouldTrackDispatchChannelSize() {
        // Initially empty
        assertThat(schedulerService.getDispatchChannelSize()).isEqualTo(0);
        
        // Add job to dispatch channel
        dispatchChannel.dispatch(UUID.randomUUID());
        
        // Should show size
        assertThat(schedulerService.getDispatchChannelSize()).isEqualTo(1);
    }
    
    private RegistrationJob createPendingJob(UUID jobId, Instant startAt) {
        RegistrationJob job = RegistrationJob.create(
            UUID.randomUUID(),
            "123",
            "456",
            startAt,
            "test-key-" + jobId,
            5,
            30000L
        );
        
        // Use reflection to set the ID since records are immutable
        try {
            java.lang.reflect.Constructor<RegistrationJob> constructor = RegistrationJob.class.getDeclaredConstructor(
                UUID.class, UUID.class, String.class, String.class, Instant.class,
                JobStatus.class, String.class, int.class, long.class,
                Instant.class, Instant.class, Instant.class, Instant.class, boolean.class
            );
            constructor.setAccessible(true);
            
            return constructor.newInstance(
                jobId, job.userId(), job.courseSubjectId(), job.periodId(), startAt,
                JobStatus.PENDING, job.idempotencyKey(), job.maxAttempts(), job.maxDurationMs(),
                job.createdAt(), job.updatedAt(), job.successAt(), job.lastAttemptAt(), job.billed()
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to create test job", e);
        }
    }
}
