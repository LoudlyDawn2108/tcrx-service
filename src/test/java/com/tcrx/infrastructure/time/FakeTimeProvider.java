package com.tcrx.infrastructure.time;

import java.time.Instant;

/**
 * Fake time provider implementation for testing that allows controlling time.
 */
public class FakeTimeProvider implements TimeProvider {
    
    private Instant currentTime;
    
    public FakeTimeProvider(Instant initialTime) {
        this.currentTime = initialTime;
    }
    
    public FakeTimeProvider() {
        this(Instant.now());
    }
    
    @Override
    public Instant now() {
        return currentTime;
    }
    
    /**
     * Sets the current time to a specific instant.
     */
    public void setTime(Instant time) {
        this.currentTime = time;
    }
    
    /**
     * Advances time by the specified number of seconds.
     */
    public void advanceBySeconds(long seconds) {
        this.currentTime = this.currentTime.plusSeconds(seconds);
    }
    
    /**
     * Advances time by the specified number of milliseconds.
     */
    public void advanceByMillis(long millis) {
        this.currentTime = this.currentTime.plusMillis(millis);
    }
    
    /**
     * Resets time to the specified instant.
     */
    public void reset(Instant time) {
        this.currentTime = time;
    }
}
