package com.tcrx.dispatcher.service;

/**
 * Service for registering with upstream university API.
 * This interface abstracts the actual HTTP communication.
 */
public interface UpstreamRegistrationService {
    
    /**
     * Attempts to register for a course.
     * 
     * @param userId the user ID
     * @param courseSubjectId the course subject ID
     * @param periodId the period ID
     * @param timeoutMs the timeout in milliseconds
     * @return the registration result
     */
    RegistrationResult register(String userId, String courseSubjectId, String periodId, long timeoutMs);
    
    /**
     * Result of a registration attempt.
     */
    record RegistrationResult(
        boolean success,
        int httpStatus,
        String errorCode,
        String message,
        long latencyMs
    ) {
        
        /**
         * Creates a successful result.
         */
        public static RegistrationResult success(long latencyMs) {
            return new RegistrationResult(true, 200, null, "Registration successful", latencyMs);
        }
        
        /**
         * Creates a failed result.
         */
        public static RegistrationResult failure(int httpStatus, String errorCode, String message, long latencyMs) {
            return new RegistrationResult(false, httpStatus, errorCode, message, latencyMs);
        }
        
        /**
         * Creates a timeout result.
         */
        public static RegistrationResult timeout(long latencyMs) {
            return new RegistrationResult(false, 0, "TIMEOUT", "Request timed out", latencyMs);
        }
        
        /**
         * Creates an error result for unexpected exceptions.
         */
        public static RegistrationResult error(String message, long latencyMs) {
            return new RegistrationResult(false, 0, "ERROR", message, latencyMs);
        }
        
        /**
         * Determines if this is a terminal failure (should not retry).
         * Terminal failures are 4xx errors except 429 (Too Many Requests).
         */
        public boolean isTerminalFailure() {
            return httpStatus >= 400 && httpStatus < 500 && httpStatus != 429;
        }
    }
}
