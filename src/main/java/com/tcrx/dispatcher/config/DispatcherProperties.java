package com.tcrx.dispatcher.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the dispatcher module.
 */
@ConfigurationProperties(prefix = "registration")
public record DispatcherProperties(
    RetryConfig retry,
    AttemptConfig attempt
) {
    
    public record RetryConfig(
        int maxAttempts,
        long maxDurationMs,
        long intervalMs
    ) {
        public RetryConfig {
            if (maxAttempts <= 0) {
                throw new IllegalArgumentException("maxAttempts must be positive");
            }
            if (maxDurationMs <= 0) {
                throw new IllegalArgumentException("maxDurationMs must be positive");
            }
            if (intervalMs < 0) {
                throw new IllegalArgumentException("intervalMs must be non-negative");
            }
        }
    }
    
    public record AttemptConfig(
        long timeoutMs
    ) {
        public AttemptConfig {
            if (timeoutMs <= 0) {
                throw new IllegalArgumentException("timeoutMs must be positive");
            }
        }
    }
}
