package com.tcrx.jobs.dto;

import com.tcrx.domain.model.RegistrationJobAttempt.AttemptStatus;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * DTO for job attempt information
 */
public record JobAttemptSummary(
    @JsonProperty("id") Long id,
    @JsonProperty("jobId") java.util.UUID jobId,
    @JsonProperty("attemptNumber") int attemptNumber,
    @JsonProperty("status") AttemptStatus status,
    @JsonProperty("startedAt") Instant startedAt,
    @JsonProperty("endedAt") Instant endedAt,
    @JsonProperty("httpStatus") Integer httpStatus,
    @JsonProperty("errorCode") String errorCode,
    @JsonProperty("latencyMs") Long latencyMs,
    @JsonProperty("message") String message
) {}
