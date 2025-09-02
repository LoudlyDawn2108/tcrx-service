package com.tcrx.events.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published when a user registers and receives initial credits.
 */
public record UserRegisteredEvent(
    UUID userId,
    String username,
    int initialCredits,
    Instant occurredAt
) {
    public static UserRegisteredEvent of(UUID userId, String username, int initialCredits) {
        return new UserRegisteredEvent(userId, username, initialCredits, Instant.now());
    }
}
