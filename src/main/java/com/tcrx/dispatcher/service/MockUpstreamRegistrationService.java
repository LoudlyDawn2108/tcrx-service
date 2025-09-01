package com.tcrx.dispatcher.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mock implementation of UpstreamRegistrationService for testing.
 * Simulates various failure scenarios and eventual success.
 */
@Service
@ConditionalOnProperty(name = "upstream.client.enabled", havingValue = "false", matchIfMissing = true)
public class MockUpstreamRegistrationService implements UpstreamRegistrationService {
    
    private static final Logger logger = LoggerFactory.getLogger(MockUpstreamRegistrationService.class);
    private final Random random = new Random();
    private final ConcurrentHashMap<String, AtomicInteger> attemptCounts = new ConcurrentHashMap<>();
    
    @Override
    public RegistrationResult register(String userId, String courseSubjectId, String periodId, long timeoutMs) {
        long startTime = System.currentTimeMillis();
        
        try {
            // Simulate processing time
            Thread.sleep(100 + random.nextInt(200));
            
            String key = userId + ":" + courseSubjectId + ":" + periodId;
            int attemptNumber = attemptCounts.computeIfAbsent(key, k -> new AtomicInteger(0)).incrementAndGet();
            
            long latency = System.currentTimeMillis() - startTime;
            
            logger.debug("Mock registration attempt {} for user={}, course={}, period={}", 
                        attemptNumber, userId, courseSubjectId, periodId);
            
            // Simulate different scenarios based on attempt number
            if (attemptNumber == 1) {
                // First attempt: simulate server error
                return RegistrationResult.failure(500, "INTERNAL_ERROR", "Server temporarily unavailable", latency);
            } else if (attemptNumber == 2) {
                // Second attempt: simulate rate limiting
                return RegistrationResult.failure(429, "RATE_LIMITED", "Too many requests", latency);
            } else if (attemptNumber == 3) {
                // Third attempt: simulate network timeout
                if (latency > timeoutMs / 2) {
                    return RegistrationResult.timeout(latency);
                }
                // If not timeout, simulate temporary error
                return RegistrationResult.failure(503, "SERVICE_UNAVAILABLE", "Service temporarily unavailable", latency);
            } else if (attemptNumber <= 5) {
                // Attempts 4-5: random failures
                if (random.nextDouble() < 0.3) {
                    return RegistrationResult.success(latency);
                } else {
                    return RegistrationResult.failure(500, "INTERNAL_ERROR", "Server error", latency);
                }
            } else {
                // After 5 attempts, high chance of success
                if (random.nextDouble() < 0.8) {
                    return RegistrationResult.success(latency);
                } else {
                    return RegistrationResult.failure(500, "INTERNAL_ERROR", "Server error", latency);
                }
            }
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            long latency = System.currentTimeMillis() - startTime;
            return RegistrationResult.error("Interrupted during registration", latency);
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - startTime;
            return RegistrationResult.error("Unexpected error: " + e.getMessage(), latency);
        }
    }
    
    /**
     * Resets the attempt counts for testing.
     */
    public void reset() {
        attemptCounts.clear();
    }
}
