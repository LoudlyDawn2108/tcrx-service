package com.tcrx.events.service;

import com.tcrx.dispatcher.service.JobEventPublisher;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.events.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * SSE-enabled implementation of JobEventPublisher.
 * Publishes events to connected users via Server-Sent Events.
 */
@Service
public class SseJobEventPublisher implements JobEventPublisher {
    
    private static final Logger logger = LoggerFactory.getLogger(SseJobEventPublisher.class);
    
    private final SseEventService sseEventService;
    private final RegistrationJobRepository jobRepository;
    
    public SseJobEventPublisher(SseEventService sseEventService, RegistrationJobRepository jobRepository) {
        this.sseEventService = sseEventService;
        this.jobRepository = jobRepository;
    }
    
    @Override
    public void publishAttemptStarted(UUID jobId, UUID userId, int attemptNumber) {
        logger.debug("Publishing attempt started event: jobId={}, userId={}, attemptNumber={}", 
                    jobId, userId, attemptNumber);
        
        JobAttemptEvent event = new JobAttemptEvent(
            jobId, userId, attemptNumber, true, null, null, null
        );
        
        sseEventService.broadcastEvent(event);
    }
    
    @Override
    public void publishAttemptCompleted(UUID jobId, UUID userId, int attemptNumber, boolean success, String message) {
        logger.debug("Publishing attempt completed event: jobId={}, userId={}, attemptNumber={}, success={}", 
                    jobId, userId, attemptNumber, success);
        
        JobAttemptEvent event = new JobAttemptEvent(
            jobId, userId, attemptNumber, false, success, message, null
        );
        
        sseEventService.broadcastEvent(event);
    }
    
    @Override
    public void publishJobSucceeded(UUID jobId, UUID userId, int totalAttempts) {
        logger.info("Publishing job succeeded event: jobId={}, userId={}, totalAttempts={}", 
                   jobId, userId, totalAttempts);
        
        // Get job details for the event
        jobRepository.findById(jobId).ifPresentOrElse(
            job -> {
                JobSuccessEvent event = new JobSuccessEvent(
                    jobId, userId, totalAttempts, 
                    job.courseSubjectId(), job.periodId()
                );
                sseEventService.broadcastEvent(event);
            },
            () -> logger.warn("Job not found for success event: {}", jobId)
        );
    }
    
    @Override
    public void publishJobFailed(UUID jobId, UUID userId, int totalAttempts, String reason) {
        logger.info("Publishing job failed event: jobId={}, userId={}, totalAttempts={}, reason={}", 
                   jobId, userId, totalAttempts, reason);
        
        // Get job details for the event
        jobRepository.findById(jobId).ifPresentOrElse(
            job -> {
                JobFailedEvent event = new JobFailedEvent(
                    jobId, userId, totalAttempts, reason,
                    job.courseSubjectId(), job.periodId()
                );
                sseEventService.broadcastEvent(event);
            },
            () -> logger.warn("Job not found for failed event: {}", jobId)
        );
    }
    
    /**
     * Publishes a general job update event.
     * This can be used for job status changes not covered by other specific events.
     */
    public void publishJobUpdate(UUID jobId, UUID userId) {
        logger.debug("Publishing job update event: jobId={}, userId={}", jobId, userId);
        
        jobRepository.findById(jobId).ifPresentOrElse(
            job -> {
                JobUpdateEvent event = new JobUpdateEvent(
                    jobId, userId, job.status(), job.startAt(),
                    job.courseSubjectId(), job.periodId()
                );
                sseEventService.broadcastEvent(event);
            },
            () -> logger.warn("Job not found for update event: {}", jobId)
        );
    }
}
