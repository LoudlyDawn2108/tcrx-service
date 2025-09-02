package com.tcrx.infrastructure.metrics;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO representing a summary of application metrics for the metrics API endpoint.
 */
public record MetricsSummary(
        @JsonProperty("jobs") JobMetrics jobs,
        @JsonProperty("attempts") AttemptMetrics attempts,
        @JsonProperty("queue") QueueMetrics queue
) {
    
    public record JobMetrics(
            @JsonProperty("submitted") double submitted,
            @JsonProperty("succeeded") double succeeded,
            @JsonProperty("failed") double failed,
            @JsonProperty("active") int active,
            @JsonProperty("successRate") double successRate,
            @JsonProperty("averageTimeToSuccessMs") double averageTimeToSuccessMs
    ) {}
    
    public record AttemptMetrics(
            @JsonProperty("total") double total,
            @JsonProperty("success") double success,
            @JsonProperty("failure") double failure,
            @JsonProperty("successRate") double successRate,
            @JsonProperty("averageLatencyMs") double averageLatencyMs
    ) {}
    
    public record QueueMetrics(
            @JsonProperty("depth") int depth
    ) {}
}
