package com.tcrx.events.dto;

import com.tcrx.domain.model.JobStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Event for general job status updates.
 */
public class JobUpdateEvent extends JobEvent {
    private final JobStatus status;
    private final Instant startAt;
    private final String courseSubjectId;
    private final String periodId;
    
    public JobUpdateEvent(UUID jobId, UUID userId, JobStatus status, Instant startAt, 
                         String courseSubjectId, String periodId) {
        super("job.update", jobId, userId);
        this.status = status;
        this.startAt = startAt;
        this.courseSubjectId = courseSubjectId;
        this.periodId = periodId;
    }
    
    public JobStatus getStatus() {
        return status;
    }
    
    public Instant getStartAt() {
        return startAt;
    }
    
    public String getCourseSubjectId() {
        return courseSubjectId;
    }
    
    public String getPeriodId() {
        return periodId;
    }
}
