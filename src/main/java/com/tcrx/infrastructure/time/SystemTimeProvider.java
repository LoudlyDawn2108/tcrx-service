package com.tcrx.infrastructure.time;

import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * System time provider implementation using system clock.
 */
@Component
public class SystemTimeProvider implements TimeProvider {
    
    @Override
    public Instant now() {
        return Instant.now();
    }
}
