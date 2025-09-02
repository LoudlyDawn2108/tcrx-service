package com.tcrx.events.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published when a registration job is created.
 */
public record JobCreatedEvent(
    UUID jobId,
    UUID userId,
    String courseSubjectId,
    String periodId,
    Instant startAt,
    String status,
    Instant occurredAt
) {
    public static JobCreatedEvent of(UUID jobId, UUID userId, String courseSubjectId, 
                                   String periodId, Instant startAt, String status) {
        return new JobCreatedEvent(jobId, userId, courseSubjectId, periodId, startAt, status, Instant.now());
    }
}
