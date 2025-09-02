package com.tcrx.events.api;

import com.tcrx.events.dto.JobSucceededEvent;
import com.tcrx.events.dto.JobStatusUpdateEvent;
import com.tcrx.events.dto.UserActivityEvent;

import java.util.UUID;

/**
 * Event publishing API for cross-module communication.
 * Provides methods to publish events that other modules can subscribe to.
 */
public interface EventPublisher {
    
    /**
     * Publishes a job succeeded event for billing module consumption.
     */
    void publishJobSucceeded(JobSucceededEvent event);
    
    /**
     * Publishes a job status update event for SSE streaming.
     */
    void publishJobStatusUpdate(JobStatusUpdateEvent event);
    
    /**
     * Publishes a user activity event for observability.
     */
    void publishUserActivity(UserActivityEvent event);
}
