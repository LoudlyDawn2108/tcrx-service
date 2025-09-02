package com.tcrx.events.service;

import com.tcrx.events.dto.JobStatusUpdateEvent;
import com.tcrx.events.dto.JobSucceededEvent;
import com.tcrx.events.dto.UserActivityEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Event listener service that handles domain events and publishes them to SSE.
 */
@Service
public class SseEventListener {
    
    private static final Logger logger = LoggerFactory.getLogger(SseEventListener.class);
    
    private final SseEventService sseEventService;
    
    public SseEventListener(SseEventService sseEventService) {
        this.sseEventService = sseEventService;
    }
    
    @EventListener
    public void handleJobStatusUpdate(JobStatusUpdateEvent event) {
        logger.debug("Handling job status update event: {}", event);
        sseEventService.broadcastEvent(event);
    }
    
    @EventListener
    public void handleJobSucceeded(JobSucceededEvent event) {
        logger.debug("Handling job succeeded event: {}", event);
        // Convert to status update event for SSE
        JobStatusUpdateEvent statusEvent = new JobStatusUpdateEvent(
            event.jobId(),
            event.userId(),
            "SUCCEEDED",
            "Job completed successfully",
            event.occurredAt()
        );
        sseEventService.broadcastEvent(statusEvent);
    }
    
    @EventListener
    public void handleUserActivity(UserActivityEvent event) {
        logger.debug("Handling user activity event: {}", event);
        // Could be used for activity tracking UI
        sseEventService.broadcastEvent(event);
    }
}
