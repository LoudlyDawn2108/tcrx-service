package com.tcrx.jobs.service;

import com.tcrx.credits.config.PricingProperties;
import com.tcrx.credits.service.CreditLedger;
import com.tcrx.infrastructure.metrics.MetricsService;
import com.tcrx.jobs.dto.BulkCreateJobRequest;
import com.tcrx.jobs.dto.BulkCreateJobResponse;
import com.tcrx.jobs.dto.CreateJobRequest;
import com.tcrx.jobs.dto.JobSummary;
import com.tcrx.jobs.model.JobStatus;
import com.tcrx.jobs.model.RegistrationJob;
import com.tcrx.jobs.repository.RegistrationJobAttemptRepository;
import com.tcrx.jobs.repository.RegistrationJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    private RegistrationJobRepository jobRepository;
    
    @Mock
    private RegistrationJobAttemptRepository attemptRepository;
    
    @Mock
    private CreditLedger creditLedger;
    
    @Mock
    private PricingProperties pricingProperties;
    
    @Mock
    private MetricsService metricsService;
    
    @InjectMocks
    private JobService jobService;
    
    private UUID userId;
    private CreateJobRequest createJobRequest;
    private RegistrationJob job;
    
    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        createJobRequest = new CreateJobRequest(
            "CS101",
            "FALL2023",
            null, // startAt will default to now
            "idempotency-key-123",
            null, // maxAttempts will use default
            null  // maxDurationMs will use default
        );
        
        job = RegistrationJob.create(
            userId,
            "CS101", 
            "FALL2023",
            Instant.now(),
            "idempotency-key-123",
            100,
            30000L
        ).withStatus(JobStatus.READY);
        
        // Set default values via reflection
        ReflectionTestUtils.setField(jobService, "defaultMaxAttempts", 100);
        ReflectionTestUtils.setField(jobService, "defaultMaxDurationMs", 30000L);
        
        lenient().when(pricingProperties.pricePerSuccess()).thenReturn(1L);
    }
    
    @Test
    void createJob_WithSufficientCredits_ShouldCreateNewJob() {
        // Given
        when(jobRepository.findByIdempotencyKey("idempotency-key-123")).thenReturn(Optional.empty());
        when(creditLedger.balance(userId)).thenReturn(10L);
        when(jobRepository.save(any(RegistrationJob.class))).thenReturn(job);
        when(attemptRepository.countByJobId(any(UUID.class))).thenReturn(0);
        
        // When
        JobSummary result = jobService.createJob(userId, createJobRequest);
        
        // Then
        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(job.id());
        assertThat(result.status()).isEqualTo(JobStatus.READY);
        assertThat(result.courseSubjectId()).isEqualTo("CS101");
        assertThat(result.periodId()).isEqualTo("FALL2023");
        
        verify(jobRepository).save(any(RegistrationJob.class));
    }
    
    @Test
    void createJob_WithInsufficientCredits_ShouldThrowException() {
        // Given
        when(jobRepository.findByIdempotencyKey("idempotency-key-123")).thenReturn(Optional.empty());
        when(creditLedger.balance(userId)).thenReturn(0L);
        
        // When & Then
        assertThatThrownBy(() -> jobService.createJob(userId, createJobRequest))
            .isInstanceOf(JobService.InsufficientCreditsException.class)
            .hasMessageContaining("Insufficient credits");
        
        verify(jobRepository, never()).save(any());
    }
    
    @Test
    void createJob_WithExistingIdempotencyKey_ShouldReturnExistingJob() {
        // Given
        when(jobRepository.findByIdempotencyKey("idempotency-key-123")).thenReturn(Optional.of(job));
        when(attemptRepository.countByJobId(any(UUID.class))).thenReturn(2);
        
        // When
        JobSummary result = jobService.createJob(userId, createJobRequest);
        
        // Then
        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(job.id());
        assertThat(result.attemptsCount()).isEqualTo(2);
        
        verify(creditLedger, never()).balance(any());
        verify(jobRepository, never()).save(any());
    }
    
    @Test
    void createJob_WithFutureStartTime_ShouldCreatePendingJob() {
        // Given
        Instant futureTime = Instant.now().plusSeconds(3600);
        CreateJobRequest futureJobRequest = new CreateJobRequest(
            "CS101", "FALL2023", futureTime, "future-key", null, null
        );
        
        when(jobRepository.findByIdempotencyKey("future-key")).thenReturn(Optional.empty());
        when(creditLedger.balance(userId)).thenReturn(10L);
        when(jobRepository.save(any(RegistrationJob.class))).thenAnswer(invocation -> {
            RegistrationJob savedJob = invocation.getArgument(0);
            return savedJob.withStatus(JobStatus.PENDING);
        });
        when(attemptRepository.countByJobId(any())).thenReturn(0);
        
        // When
        JobSummary result = jobService.createJob(userId, futureJobRequest);
        
        // Then
        assertThat(result.status()).isEqualTo(JobStatus.PENDING);
        
        verify(jobRepository).save(argThat(job -> job.status() == JobStatus.PENDING));
    }
    
    @Test
    void createJob_WithRaceCondition_ShouldReturnExistingJob() {
        // Given
        when(jobRepository.findByIdempotencyKey("idempotency-key-123"))
            .thenReturn(Optional.empty()) // First check
            .thenReturn(Optional.of(job)); // After race condition
        when(creditLedger.balance(userId)).thenReturn(10L);
        when(jobRepository.save(any(RegistrationJob.class)))
            .thenThrow(new DataIntegrityViolationException("Duplicate key"));
        when(attemptRepository.countByJobId(any(UUID.class))).thenReturn(0);
        
        // When
        JobSummary result = jobService.createJob(userId, createJobRequest);
        
        // Then
        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(job.id());
    }
    
    @Test
    void createJobs_WithMixedIdempotencyKeys_ShouldReturnCorrectCounts() {
        // Given
        CreateJobRequest newJobRequest = new CreateJobRequest(
            "CS102", "FALL2023", null, "new-key", null, null
        );
        CreateJobRequest existingJobRequest = new CreateJobRequest(
            "CS103", "FALL2023", null, "existing-key", null, null
        );
        
        BulkCreateJobRequest bulkRequest = new BulkCreateJobRequest(
            List.of(newJobRequest, existingJobRequest)
        );
        
        RegistrationJob existingJob = RegistrationJob.create(
            userId, "CS103", "FALL2023", Instant.now(), "existing-key", 100, 30000L
        ).withStatus(JobStatus.READY);
        
        when(jobRepository.findByIdempotencyKey("new-key")).thenReturn(Optional.empty());
        when(jobRepository.findByIdempotencyKey("existing-key")).thenReturn(Optional.of(existingJob));
        when(creditLedger.balance(userId)).thenReturn(10L);
        when(jobRepository.save(any(RegistrationJob.class))).thenReturn(job);
        when(attemptRepository.countByJobId(any())).thenReturn(0);
        
        // When
        BulkCreateJobResponse result = jobService.createJobs(userId, bulkRequest);
        
        // Then
        assertThat(result.totalRequested()).isEqualTo(2);
        assertThat(result.totalCreated()).isEqualTo(1);
        assertThat(result.totalExisting()).isEqualTo(1);
        assertThat(result.created()).hasSize(1);
        assertThat(result.existing()).hasSize(1);
    }
    
    @Test
    void markReady_ShouldUpdateJobStatus() {
        // Given
        UUID jobId = UUID.randomUUID();
        when(jobRepository.markReady(eq(jobId), any(Instant.class))).thenReturn(1);
        
        // When
        boolean result = jobService.markReady(jobId);
        
        // Then
        assertThat(result).isTrue();
        verify(jobRepository).markReady(eq(jobId), any(Instant.class));
    }
    
    @Test
    void transition_ShouldUpdateJobStatus() {
        // Given
        UUID jobId = UUID.randomUUID();
        when(jobRepository.transition(eq(jobId), eq(JobStatus.READY), eq(JobStatus.IN_PROGRESS), any(Instant.class)))
            .thenReturn(1);
        
        // When
        boolean result = jobService.transition(jobId, JobStatus.READY, JobStatus.IN_PROGRESS);
        
        // Then
        assertThat(result).isTrue();
        verify(jobRepository).transition(eq(jobId), eq(JobStatus.READY), eq(JobStatus.IN_PROGRESS), any(Instant.class));
    }
    
    @Test
    void markSucceededIfNot_ShouldReturnTrueWhenJobUpdated() {
        // Given
        UUID jobId = UUID.randomUUID();
        when(jobRepository.markSucceededIfNot(eq(jobId), any(Instant.class))).thenReturn(1);
        
        // When
        boolean result = jobService.markSucceededIfNot(jobId);
        
        // Then
        assertThat(result).isTrue();
        verify(jobRepository).markSucceededIfNot(eq(jobId), any(Instant.class));
    }
    
    @Test
    void getJobsForUser_WithStatusFilter_ShouldReturnFilteredJobs() {
        // Given
        List<RegistrationJob> jobs = List.of(job);
        when(jobRepository.findByUserIdAndStatusOrderByCreatedAtDesc(userId, JobStatus.READY, 10))
            .thenReturn(jobs);
        when(attemptRepository.countByJobId(any(UUID.class))).thenReturn(3);
        
        // When
        List<JobSummary> result = jobService.getJobsForUser(userId, 10, JobStatus.READY);
        
        // Then
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().attemptsCount()).isEqualTo(3);
        assertThat(result.getFirst().status()).isEqualTo(JobStatus.READY);
    }
    
    @Test
    void getJobsForUser_WithoutStatusFilter_ShouldReturnAllJobs() {
        // Given
        List<RegistrationJob> jobs = List.of(job);
        when(jobRepository.findByUserIdOrderByCreatedAtDesc(userId, 10)).thenReturn(jobs);
        when(attemptRepository.countByJobId(any(UUID.class))).thenReturn(1);
        
        // When
        List<JobSummary> result = jobService.getJobsForUser(userId, 10, null);
        
        // Then
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().attemptsCount()).isEqualTo(1);
    }
}
