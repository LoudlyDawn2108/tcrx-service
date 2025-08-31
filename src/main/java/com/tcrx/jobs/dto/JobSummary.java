package com.tcrx.jobs.dto;

import com.tcrx.domain.model.JobStatus;

import java.time.Instant;
import java.util.UUID;

public record JobSummary(
    UUID id,
    JobStatus status,
    Instant startAt,
    String courseSubjectId,
    String periodId,
    int attemptsCount,
    Instant successAt,
    boolean billed
) {
}
