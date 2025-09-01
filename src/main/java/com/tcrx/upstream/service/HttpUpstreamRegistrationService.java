package com.tcrx.upstream.service;

import com.tcrx.dispatcher.service.UpstreamRegistrationService;
import com.tcrx.upstream.dto.UpstreamResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Real implementation of UpstreamRegistrationService using HTTP client.
 */
@Service
@ConditionalOnProperty(name = "upstream.client.enabled", havingValue = "true", matchIfMissing = false)
public class HttpUpstreamRegistrationService implements UpstreamRegistrationService {
    
    private static final Logger logger = LoggerFactory.getLogger(HttpUpstreamRegistrationService.class);
    
    private final UpstreamClient upstreamClient;
    
    public HttpUpstreamRegistrationService(UpstreamClient upstreamClient) {
        this.upstreamClient = upstreamClient;
    }
    
    @Override
    public RegistrationResult register(String userId, String courseSubjectId, String periodId, long timeoutMs) {
        long startTime = System.currentTimeMillis();
        
        try {
            UUID userUuid = UUID.fromString(userId);
            
            // For MVP, derive personId and subjectId from courseSubjectId
            // In production, these would come from the job parameters
            String personId = userUuid.toString().replace("-", "").substring(0, 8); // Mock personId
            String subjectId = courseSubjectId; // For simplicity, assume they're the same
            
            UpstreamResult result = upstreamClient.register(
                userUuid, 
                courseSubjectId, 
                subjectId, 
                personId, 
                periodId, 
                timeoutMs
            );
            
            long latency = System.currentTimeMillis() - startTime;
            
            return switch (result.status()) {
                case SUCCESS -> RegistrationResult.success(latency);
                case RETRYABLE -> RegistrationResult.failure(
                    result.httpStatus(), 
                    "RETRYABLE", 
                    result.bodyMessage(), 
                    latency
                );
                case TERMINAL -> RegistrationResult.failure(
                    result.httpStatus(), 
                    "TERMINAL", 
                    result.bodyMessage(), 
                    latency
                );
            };
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid user ID format: {}", userId, e);
            long latency = System.currentTimeMillis() - startTime;
            return RegistrationResult.failure(400, "INVALID_USER_ID", "Invalid user ID format", latency);
        } catch (Exception e) {
            logger.error("Unexpected error during registration", e);
            long latency = System.currentTimeMillis() - startTime;
            return RegistrationResult.error("Unexpected error: " + e.getMessage(), latency);
        }
    }
}
