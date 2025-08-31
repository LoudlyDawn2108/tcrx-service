package com.tcrx.infrastructure.time;

import java.time.Instant;

/**
 * Abstraction for time provider to enable testing with fake clocks.
 */
public interface TimeProvider {
    
    /**
     * Returns the current instant.
     */
    Instant now();
    
    /**
     * Returns the current time in milliseconds since epoch.
     */
    default long millis() {
        return now().toEpochMilli();
    }
}
