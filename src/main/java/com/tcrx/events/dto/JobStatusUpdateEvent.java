package com.tcrx.events.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Event published when a job status changes, for SSE streaming.
 */
public record JobStatusUpdateEvent(
    UUID jobId,
    UUID userId,
    String status,
    String message,
    Instant timestamp
) {
}
