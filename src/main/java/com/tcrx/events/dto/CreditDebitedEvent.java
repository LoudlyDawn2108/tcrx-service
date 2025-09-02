package com.tcrx.events.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published when credits are debited from a user's account.
 */
public record CreditDebitedEvent(
    UUID userId,
    int amount,
    String reason,
    UUID jobId,
    Instant occurredAt
) {
    public static CreditDebitedEvent of(UUID userId, int amount, String reason, UUID jobId) {
        return new CreditDebitedEvent(userId, amount, reason, jobId, Instant.now());
    }
}
