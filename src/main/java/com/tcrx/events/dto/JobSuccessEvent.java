package com.tcrx.events.dto;

import java.util.UUID;

/**
 * Event for successful job completion.
 */
public class JobSuccessEvent extends JobEvent {
    private final int totalAttempts;
    private final String courseSubjectId;
    private final String periodId;
    
    public JobSuccessEvent(UUID jobId, UUID userId, int totalAttempts, 
                          String courseSubjectId, String periodId) {
        super("job.success", jobId, userId);
        this.totalAttempts = totalAttempts;
        this.courseSubjectId = courseSubjectId;
        this.periodId = periodId;
    }
    
    public int getTotalAttempts() {
        return totalAttempts;
    }
    
    public String getCourseSubjectId() {
        return courseSubjectId;
    }
    
    public String getPeriodId() {
        return periodId;
    }
}
