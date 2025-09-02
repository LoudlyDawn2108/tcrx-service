package com.tcrx.credits.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("user_credits_ledger")
public record CreditLedgerEntry(
    @Id Long id,
    @Column("user_id") UUID userId,
    int delta,
    CreditReason reason,
    @Column("job_id") UUID jobId,
    @ReadOnlyProperty @Column("created_at") Instant createdAt
) {
    public static CreditLedgerEntry create(UUID userId, int delta, CreditReason reason, UUID jobId) {
        return new CreditLedgerEntry(
            null, // Auto-generated
            userId,
            delta,
            reason,
            jobId,
            null // Let database handle timestamp
        );
    }
    
    public static CreditLedgerEntry create(UUID userId, int delta, CreditReason reason) {
        return create(userId, delta, reason, null);
    }
    
    public enum CreditReason {
        INITIAL_GRANT,
        PURCHASE,
        JOB_SUCCESS_DEBIT,
        JOB_SUCCESS,
        REFUND,
        ADMIN_ADJUSTMENT,
        SIGNUP_BONUS,
        MANUAL_GRANT
    }
}
