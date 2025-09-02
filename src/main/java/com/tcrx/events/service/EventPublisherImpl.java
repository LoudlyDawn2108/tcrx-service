package com.tcrx.events.service;

import com.tcrx.events.api.EventPublisher;
import com.tcrx.events.dto.JobSucceededEvent;
import com.tcrx.events.dto.JobStatusUpdateEvent;
import com.tcrx.events.dto.UserActivityEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Implementation of EventPublisher using Spring's ApplicationEventPublisher.
 */
@Service
public class EventPublisherImpl implements EventPublisher {
    
    private final ApplicationEventPublisher applicationEventPublisher;
    
    public EventPublisherImpl(ApplicationEventPublisher applicationEventPublisher) {
        this.applicationEventPublisher = applicationEventPublisher;
    }
    
    @Override
    public void publishJobSucceeded(JobSucceededEvent event) {
        applicationEventPublisher.publishEvent(event);
    }
    
    @Override
    public void publishJobStatusUpdate(JobStatusUpdateEvent event) {
        applicationEventPublisher.publishEvent(event);
    }
    
    @Override
    public void publishUserActivity(UserActivityEvent event) {
        applicationEventPublisher.publishEvent(event);
    }
}
