package com.tcrx.domain.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("registration_jobs")
public record RegistrationJob(
    @Id UUID id,
    @Column("user_id") UUID userId,
    @Column("course_subject_id") String courseSubjectId,
    @Column("period_id") String periodId,
    @Column("start_at") Instant startAt,
    JobStatus status,
    @Column("idempotency_key") String idempotencyKey,
    @Column("max_attempts") int maxAttempts,
    @Column("max_duration_ms") long maxDurationMs,
    @ReadOnlyProperty @Column("created_at") Instant createdAt,
    @Column("updated_at") Instant updatedAt,
    @Column("success_at") Instant successAt,
    @Column("last_attempt_at") Instant lastAttemptAt,
    boolean billed
) implements Persistable<UUID> {
    
    @Override
    public UUID getId() {
        return id;
    }
    
    @Override
    public boolean isNew() {
        return createdAt == null;
    }
    public static RegistrationJob create(
        UUID userId,
        String courseSubjectId,
        String periodId,
        Instant startAt,
        String idempotencyKey,
        int maxAttempts,
        long maxDurationMs
    ) {
        return new RegistrationJob(
            UUID.randomUUID(),
            userId,
            courseSubjectId,
            periodId,
            startAt,
            JobStatus.PENDING,
            idempotencyKey,
            maxAttempts,
            maxDurationMs,
            null, // Let database handle created_at
            Instant.now(),
            null,
            null,
            false
        );
    }
    
    public RegistrationJob withStatus(JobStatus newStatus) {
        return new RegistrationJob(
            id, userId, courseSubjectId, periodId, startAt,
            newStatus, idempotencyKey, maxAttempts, maxDurationMs,
            createdAt, Instant.now(), successAt, lastAttemptAt, billed
        );
    }
    
    public RegistrationJob withSuccessAt(Instant successAt) {
        return new RegistrationJob(
            id, userId, courseSubjectId, periodId, startAt,
            status, idempotencyKey, maxAttempts, maxDurationMs,
            createdAt, Instant.now(), successAt, lastAttemptAt, billed
        );
    }
    
    public RegistrationJob withLastAttemptAt(Instant lastAttemptAt) {
        return new RegistrationJob(
            id, userId, courseSubjectId, periodId, startAt,
            status, idempotencyKey, maxAttempts, maxDurationMs,
            createdAt, Instant.now(), successAt, lastAttemptAt, billed
        );
    }
    
    public RegistrationJob markBilled() {
        return new RegistrationJob(
            id, userId, courseSubjectId, periodId, startAt,
            status, idempotencyKey, maxAttempts, maxDurationMs,
            createdAt, Instant.now(), successAt, lastAttemptAt, true
        );
    }
}
