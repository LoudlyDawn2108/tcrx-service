package com.tcrx.events.dto;

import java.util.UUID;

/**
 * Event for failed job completion.
 */
public class JobFailedEvent extends JobEvent {
    private final int totalAttempts;
    private final String reason;
    private final String courseSubjectId;
    private final String periodId;
    
    public JobFailedEvent(UUID jobId, UUID userId, int totalAttempts, String reason,
                         String courseSubjectId, String periodId) {
        super("job.failed", jobId, userId);
        this.totalAttempts = totalAttempts;
        this.reason = reason;
        this.courseSubjectId = courseSubjectId;
        this.periodId = periodId;
    }
    
    public int getTotalAttempts() {
        return totalAttempts;
    }
    
    public String getReason() {
        return reason;
    }
    
    public String getCourseSubjectId() {
        return courseSubjectId;
    }
    
    public String getPeriodId() {
        return periodId;
    }
}
