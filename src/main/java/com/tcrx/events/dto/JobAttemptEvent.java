package com.tcrx.events.dto;

import java.util.UUID;

/**
 * Event for job attempt updates.
 */
public class JobAttemptEvent extends JobEvent {
    private final int attemptNumber;
    private final boolean started;
    private final Boolean success;
    private final String message;
    private final Integer httpStatus;
    
    public JobAttemptEvent(UUID jobId, UUID userId, int attemptNumber, boolean started, 
                          Boolean success, String message, Integer httpStatus) {
        super("job.attempt", jobId, userId);
        this.attemptNumber = attemptNumber;
        this.started = started;
        this.success = success;
        this.message = message;
        this.httpStatus = httpStatus;
    }
    
    public int getAttemptNumber() {
        return attemptNumber;
    }
    
    public boolean isStarted() {
        return started;
    }
    
    public Boolean getSuccess() {
        return success;
    }
    
    public String getMessage() {
        return message;
    }
    
    public Integer getHttpStatus() {
        return httpStatus;
    }
}
