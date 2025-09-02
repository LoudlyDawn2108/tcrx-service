package com.tcrx.events.dto;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.time.Instant;
import java.util.UUID;

/**
 * Base class for all job-related events sent via SSE.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = JobUpdateEvent.class, name = "job.update"),
    @JsonSubTypes.Type(value = JobAttemptEvent.class, name = "job.attempt"),
    @JsonSubTypes.Type(value = JobSuccessEvent.class, name = "job.success"),
    @JsonSubTypes.Type(value = JobFailedEvent.class, name = "job.failed")
})
public abstract class JobEvent {
    private final String type;
    private final UUID jobId;
    private final UUID userId;
    private final Instant timestamp;
    
    protected JobEvent(String type, UUID jobId, UUID userId) {
        this.type = type;
        this.jobId = jobId;
        this.userId = userId;
        this.timestamp = Instant.now();
    }
    
    public String getType() {
        return type;
    }
    
    public UUID getJobId() {
        return jobId;
    }
    
    public UUID getUserId() {
        return userId;
    }
    
    public Instant getTimestamp() {
        return timestamp;
    }
}
