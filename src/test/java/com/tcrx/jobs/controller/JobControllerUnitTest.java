package com.tcrx.jobs.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tcrx.auth.service.JwtService;
import com.tcrx.domain.model.JobStatus;
import com.tcrx.jobs.dto.*;
import com.tcrx.jobs.service.JobService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobControllerUnitTest {

    @Mock
    private JobService jobService;
    
    @Mock
    private JwtService jwtService;
    
    @Mock
    private HttpServletRequest httpServletRequest;
    
    @InjectMocks
    private JobController jobController;
    
    private UUID userId;
    private String authToken;
    private CreateJobRequest createJobRequest;
    private JobSummary jobSummary;
    
    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        authToken = "Bearer valid-token";
        
        createJobRequest = new CreateJobRequest(
            "CS101",
            "FALL2023", 
            null,
            "idempotency-key-123",
            null,
            null
        );
        
        jobSummary = new JobSummary(
            UUID.randomUUID(),
            JobStatus.READY,
            Instant.now(),
            "CS101",
            "FALL2023",
            0,
            null,
            false
        );
    }
    
    private void setupJwtMocking() {
        when(httpServletRequest.getHeader("Authorization")).thenReturn(authToken);
        when(jwtService.parseToken("valid-token")).thenReturn(new JwtService.JwtPrincipal(userId, "test@example.com"));
    }
    
    @Test
    void createJob_WithValidRequest_ShouldReturnCreatedJob() {
        // Given
        setupJwtMocking();
        when(jobService.createJob(userId, createJobRequest)).thenReturn(jobSummary);
        
        // When
        ResponseEntity<?> response = jobController.createJob(createJobRequest, httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(jobSummary);
        
        verify(jobService).createJob(userId, createJobRequest);
    }
    
    @Test
    void createJob_WithInsufficientCredits_ShouldThrowException() {
        // Given
        setupJwtMocking();
        when(jobService.createJob(userId, createJobRequest))
            .thenThrow(new JobService.InsufficientCreditsException("Insufficient credits"));
        
        // When & Then
        assertThatThrownBy(() -> jobController.createJob(createJobRequest, httpServletRequest))
            .isInstanceOf(JobService.InsufficientCreditsException.class)
            .hasMessage("Insufficient credits");
        
        verify(jobService).createJob(userId, createJobRequest);
    }
    
    @Test
    void createJobs_WithValidRequest_ShouldReturnBulkResponse() {
        // Given
        setupJwtMocking();
        BulkCreateJobRequest bulkRequest = new BulkCreateJobRequest(List.of(createJobRequest));
        BulkCreateJobResponse bulkResponse = new BulkCreateJobResponse(
            List.of(jobSummary), List.of(), 1, 1, 0
        );
        
        when(jobService.createJobs(userId, bulkRequest)).thenReturn(bulkResponse);
        
        // When
        ResponseEntity<?> response = jobController.createJobs(bulkRequest, httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(bulkResponse);
        
        verify(jobService).createJobs(userId, bulkRequest);
    }
    
    @Test
    void getJob_WhenJobExists_ShouldReturnJob() {
        // Given
        UUID jobId = jobSummary.id();
        when(jobService.getJob(jobId)).thenReturn(Optional.of(jobSummary));
        
        // When
        ResponseEntity<?> response = jobController.getJob(jobId);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(jobSummary);
        
        verify(jobService).getJob(jobId);
    }
    
    @Test
    void getJob_WhenJobNotExists_ShouldReturnNotFound() {
        // Given
        UUID jobId = UUID.randomUUID();
        when(jobService.getJob(jobId)).thenReturn(Optional.empty());
        
        // When
        ResponseEntity<?> response = jobController.getJob(jobId);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        
        verify(jobService).getJob(jobId);
    }
    
    @Test
    void getJobs_ShouldReturnJobsList() {
        // Given
        setupJwtMocking();
        List<JobSummary> jobs = List.of(jobSummary);
        when(jobService.getJobsForUser(userId, 50, null)).thenReturn(jobs);
        
        // When
        ResponseEntity<?> response = jobController.getJobs(50, null, httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(jobs);
        
        verify(jobService).getJobsForUser(userId, 50, null);
    }
    
    @Test
    void getJobs_WithStatusFilter_ShouldReturnFilteredJobs() {
        // Given
        setupJwtMocking();
        List<JobSummary> jobs = List.of(jobSummary);
        when(jobService.getJobsForUser(userId, 20, JobStatus.READY)).thenReturn(jobs);
        
        // When
        ResponseEntity<?> response = jobController.getJobs(20, JobStatus.READY, httpServletRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(jobs);
        
        verify(jobService).getJobsForUser(userId, 20, JobStatus.READY);
    }
    
    @Test
    void getJobAttempts_ShouldReturnAttempts() {
        // Given
        UUID jobId = UUID.randomUUID();
        List<JobAttemptSummary> attempts = List.of(
            new JobAttemptSummary(
                1L, 
                jobId, 
                1, 
                com.tcrx.domain.model.RegistrationJobAttempt.AttemptStatus.SUCCESS,
                Instant.now().minusSeconds(60),
                Instant.now().minusSeconds(30),
                200,
                null,
                500L,
                "Success"
            )
        );
        
        when(jobService.getJobAttempts(jobId, false)).thenReturn(attempts);
        
        // When
        ResponseEntity<List<JobAttemptSummary>> response = jobController.getJobAttempts(jobId, false);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(attempts);
        
        verify(jobService).getJobAttempts(jobId, false);
    }
    
    @Test
    void getJobAttempts_WithIncludeOld_ShouldReturnAllAttempts() {
        // Given
        UUID jobId = UUID.randomUUID();
        List<JobAttemptSummary> attempts = List.of(
            new JobAttemptSummary(
                1L, 
                jobId, 
                1, 
                com.tcrx.domain.model.RegistrationJobAttempt.AttemptStatus.SUCCESS,
                Instant.now().minusSeconds(60),
                Instant.now().minusSeconds(30),
                200,
                null,
                500L,
                "Success"
            )
        );
        
        when(jobService.getJobAttempts(jobId, true)).thenReturn(attempts);
        
        // When
        ResponseEntity<List<JobAttemptSummary>> response = jobController.getJobAttempts(jobId, true);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(attempts);
        
        verify(jobService).getJobAttempts(jobId, true);
    }
}
