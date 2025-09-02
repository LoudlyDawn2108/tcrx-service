package com.tcrx.events.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published when a job succeeds and billing should be triggered.
 */
public record JobSucceededEvent(
    UUID jobId,
    UUID userId,
    String courseSubjectId,
    String periodId,
    int totalAttempts,
    Instant occurredAt
) {
    public static JobSucceededEvent of(UUID jobId, UUID userId, String courseSubjectId, 
                                     String periodId, int totalAttempts) {
        return new JobSucceededEvent(jobId, userId, courseSubjectId, periodId, totalAttempts, Instant.now());
    }
}
