package com.tcrx.jobs.controller;

import com.tcrx.auth.service.AuthenticationRequiredException;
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

/**
 * REST controller for job-related operations.
 * Provides endpoints for creating, retrieving, and managing registration jobs.
 */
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
    
    /**
     * Create a new registration job
     * @param request Job creation request
     * @param httpRequest HTTP request for JWT extraction
     * @return Created job summary
     */
    @PostMapping
    public ResponseEntity<JobSummary> createJob(@Valid @RequestBody CreateJobRequest request, HttpServletRequest httpRequest) {
        UUID userId = getUserIdFromRequest(httpRequest);
        JobSummary job = jobService.createJob(userId, request);
        logger.info("Created job {} for user {}", job.id(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(job);
    }
    
    /**
     * Create multiple registration jobs in bulk
     * @param request Bulk job creation request
     * @param httpRequest HTTP request for JWT extraction
     * @return Bulk creation response with statistics
     */
    @PostMapping("/bulk")
    public ResponseEntity<BulkCreateJobResponse> createJobs(@Valid @RequestBody BulkCreateJobRequest request, HttpServletRequest httpRequest) {
        UUID userId = getUserIdFromRequest(httpRequest);
        BulkCreateJobResponse response = jobService.createJobs(userId, request);
        logger.info("Bulk created {} jobs for user {} (new: {}, existing: {})", 
            response.totalRequested(), userId, response.totalCreated(), response.totalExisting());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    /**
     * Retrieve a specific job by ID
     * @param id Job ID
     * @return Job summary or 404 if not found
     */
    @GetMapping("/{id}")
    public ResponseEntity<JobSummary> getJob(@PathVariable UUID id) {
        return jobService.getJob(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Retrieve jobs for the authenticated user
     * @param limit Maximum number of jobs to return (default 50)
     * @param status Optional status filter
     * @param httpRequest HTTP request for JWT extraction
     * @return List of job summaries
     */
    @GetMapping
    public ResponseEntity<List<JobSummary>> getJobs(
        @RequestParam(defaultValue = "50") int limit,
        @RequestParam(required = false) JobStatus status,
        HttpServletRequest httpRequest
    ) {
        UUID userId = getUserIdFromRequest(httpRequest);
        List<JobSummary> jobs = jobService.getJobsForUser(userId, limit, status);
        logger.debug("Retrieved {} jobs for user {} with status filter: {}", jobs.size(), userId, status);
        return ResponseEntity.ok(jobs);
    }
    
    /**
     * Retrieve attempts for a specific job
     * @param id Job ID
     * @param includeOld Whether to include attempts older than retention period
     * @return List of job attempts
     */
    @GetMapping("/{id}/attempts")
    public ResponseEntity<List<JobAttemptSummary>> getJobAttempts(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "false") boolean includeOld
    ) {
        List<JobAttemptSummary> attempts = jobService.getJobAttempts(id, includeOld);
        logger.debug("Retrieved {} attempts for job {} (includeOld: {})", attempts.size(), id, includeOld);
        return ResponseEntity.ok(attempts);
    }
    
    private UUID getUserIdFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                return jwtService.parseToken(token).userId();
            } catch (Exception e) {
                throw new AuthenticationRequiredException("Invalid JWT token");
            }
        }
        throw new AuthenticationRequiredException("No valid JWT token found");
    }
}
