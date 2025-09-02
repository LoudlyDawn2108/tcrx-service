package com.tcrx.events.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Event published for user activity tracking and observability.
 */
public record UserActivityEvent(
    UUID userId,
    String action,
    String resource,
    String details,
    Instant timestamp
) {
}
