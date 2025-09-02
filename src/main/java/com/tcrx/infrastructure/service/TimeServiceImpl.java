package com.tcrx.infrastructure.service;

import com.tcrx.infrastructure.api.TimeService;
import com.tcrx.infrastructure.time.TimeProvider;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Implementation of the public TimeService API.
 * This facade delegates to internal time services while maintaining module boundaries.
 */
@Service
public class TimeServiceImpl implements TimeService {
    
    private final TimeProvider timeProvider;
    
    public TimeServiceImpl(TimeProvider timeProvider) {
        this.timeProvider = timeProvider;
    }
    
    @Override
    public Instant now() {
        return timeProvider.now();
    }
}
