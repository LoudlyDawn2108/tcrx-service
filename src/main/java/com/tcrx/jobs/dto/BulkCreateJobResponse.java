package com.tcrx.jobs.dto;

import java.util.List;

public record BulkCreateJobResponse(
    List<JobSummary> created,
    List<JobSummary> existing,
    int totalRequested,
    int totalCreated,
    int totalExisting
) {
}
