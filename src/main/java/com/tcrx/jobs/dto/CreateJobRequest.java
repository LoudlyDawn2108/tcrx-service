package com.tcrx.jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;

public record CreateJobRequest(
    @NotBlank(message = "Course subject ID is required")
    String courseSubjectId,
    
    @NotBlank(message = "Period ID is required") 
    String periodId,
    
    Instant startAt, // Optional, defaults to now
    
    @NotBlank(message = "Idempotency key is required")
    String idempotencyKey,
    
    @Positive(message = "Max attempts must be positive")
    Integer maxAttempts, // Optional, will use default from config
    
    @Positive(message = "Max duration must be positive")
    Long maxDurationMs // Optional, will use default from config
) {
}
