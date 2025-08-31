package com.tcrx.jobs.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BulkCreateJobRequest(
    @NotEmpty(message = "Jobs list cannot be empty")
    @Size(max = 100, message = "Cannot create more than 100 jobs at once")
    @Valid
    List<CreateJobRequest> jobs
) {
}
