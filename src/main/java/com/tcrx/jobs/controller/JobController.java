package com.tcrx.jobs.controller;

import com.tcrx.auth.service.JwtService;
import com.tcrx.domain.model.JobStatus;
import com.tcrx.jobs.dto.*;
import com.tcrx.jobs.service.JobService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/jobs")
public class JobController {
    
    private static final Logger logger = LoggerFactory.getLogger(JobController.class);
    
    private final JobService jobService;
    private final JwtService jwtService;
    
    public JobController(JobService jobService, JwtService jwtService) {
        this.jobService = jobService;
        this.jwtService = jwtService;
    }
    
    @PostMapping
    public ResponseEntity<?> createJob(@Valid @RequestBody CreateJobRequest request, HttpServletRequest httpRequest) {
        try {
            UUID userId = getUserIdFromRequest(httpRequest);
            JobSummary job = jobService.createJob(userId, request);
            logger.info("Created job {} for user {}", job.id(), userId);
            return ResponseEntity.status(HttpStatus.CREATED).body(job);
        } catch (JobService.InsufficientCreditsException e) {
            logger.warn("Insufficient credits: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                .body(new ErrorResponse("INSUFFICIENT_CREDITS", e.getMessage()));
        } catch (Exception e) {
            logger.error("Error creating job", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("JOB_CREATION_FAILED", "Failed to create job"));
        }
    }
    
    @PostMapping("/bulk")
    public ResponseEntity<?> createJobs(@Valid @RequestBody BulkCreateJobRequest request, HttpServletRequest httpRequest) {
        try {
            UUID userId = getUserIdFromRequest(httpRequest);
            BulkCreateJobResponse response = jobService.createJobs(userId, request);
            logger.info("Bulk created {} jobs for user {} (new: {}, existing: {})", 
                response.totalRequested(), userId, response.totalCreated(), response.totalExisting());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (JobService.InsufficientCreditsException e) {
            logger.warn("Insufficient credits for bulk job creation: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                .body(new ErrorResponse("INSUFFICIENT_CREDITS", e.getMessage()));
        } catch (Exception e) {
            logger.error("Error creating bulk jobs", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("BULK_JOB_CREATION_FAILED", "Failed to create jobs"));
        }
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<?> getJob(@PathVariable UUID id) {
        try {
            return jobService.getJob(id)
                .map(job -> ResponseEntity.ok(job))
                .orElse(ResponseEntity.notFound().build());
        } catch (Exception e) {
            logger.error("Error retrieving job {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("JOB_RETRIEVAL_FAILED", "Failed to retrieve job"));
        }
    }
    
    @GetMapping
    public ResponseEntity<?> getJobs(
        @RequestParam(defaultValue = "50") int limit,
        @RequestParam(required = false) JobStatus status,
        HttpServletRequest httpRequest
    ) {
        try {
            UUID userId = getUserIdFromRequest(httpRequest);
            List<JobSummary> jobs = jobService.getJobsForUser(userId, limit, status);
            logger.debug("Retrieved {} jobs for user {} with status filter: {}", jobs.size(), userId, status);
            return ResponseEntity.ok(jobs);
        } catch (Exception e) {
            logger.error("Error retrieving jobs", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("JOBS_RETRIEVAL_FAILED", "Failed to retrieve jobs"));
        }
    }
    
    private UUID getUserIdFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            return jwtService.parseToken(token).userId();
        }
        throw new RuntimeException("No valid JWT token found");
    }
    
    public record ErrorResponse(String code, String message) {}
}
