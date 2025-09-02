package com.tcrx.domain.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("registration_job_attempts")
public record RegistrationJobAttempt(
    @Id Long id,
    @Column("job_id") UUID jobId,
    @Column("attempt_number") int attemptNumber,
    @ReadOnlyProperty @Column("started_at") Instant startedAt,
    @Column("ended_at") Instant endedAt,
    AttemptStatus status,
    @Column("http_status") Integer httpStatus,
    @Column("error_code") String errorCode,
    @Column("latency_ms") Long latencyMs,
    String message
) {
    public static RegistrationJobAttempt start(UUID jobId, int attemptNumber) {
        return new RegistrationJobAttempt(
            null, // Auto-generated
            jobId,
            attemptNumber,
            Instant.now(), // Set timestamp in application
            null,
            AttemptStatus.IN_PROGRESS,
            null,
            null,
            null,
            null
        );
    }
    
    public static RegistrationJobAttempt create(UUID jobId, int attemptNumber, Instant startedAt, long timeoutMs) {
        return new RegistrationJobAttempt(
            null, // Auto-generated
            jobId,
            attemptNumber,
            startedAt,
            null,
            AttemptStatus.IN_PROGRESS,
            null,
            null,
            null,
            null
        );
    }
    
    public RegistrationJobAttempt complete(
        AttemptStatus status,
        Integer httpStatus,
        String errorCode,
        String message
    ) {
        Instant endTime = Instant.now();
        long latency = endTime.toEpochMilli() - startedAt.toEpochMilli();
        
        return new RegistrationJobAttempt(
            id, jobId, attemptNumber, startedAt, endTime,
            status, httpStatus, errorCode, latency, message
        );
    }
    
    public enum AttemptStatus {
        IN_PROGRESS,
        SUCCESS,
        FAILED,
        TIMEOUT,
        CANCELLED
    }
}
