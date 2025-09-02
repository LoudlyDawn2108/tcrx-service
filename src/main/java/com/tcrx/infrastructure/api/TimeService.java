package com.tcrx.infrastructure.api;

import java.time.Instant;

/**
 * Public API for time operations.
 * This is the exposed interface for other modules to use time services.
 */
public interface TimeService {
    
    /**
     * Get current system time.
     * @return Current instant
     */
    Instant now();
}
