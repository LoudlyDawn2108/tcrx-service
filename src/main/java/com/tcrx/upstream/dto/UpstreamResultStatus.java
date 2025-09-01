package com.tcrx.upstream.dto;

/**
 * Result status for upstream registration attempts.
 */
public enum UpstreamResultStatus {
    /**
     * Registration was successful.
     */
    SUCCESS,
    
    /**
     * Registration failed but should be retried.
     * Includes 5xx errors, timeouts, network issues, and 429.
     */
    RETRYABLE,
    
    /**
     * Registration failed and should not be retried.
     * Includes 4xx errors except 429.
     */
    TERMINAL
}
