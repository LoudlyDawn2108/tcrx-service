package com.tcrx.upstream.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Service for periodic maintenance of upstream sessions.
 */
@Service
public class UpstreamSessionCleanupService {
    
    private static final Logger logger = LoggerFactory.getLogger(UpstreamSessionCleanupService.class);
    
    private final UpstreamSessionManager sessionManager;
    
    public UpstreamSessionCleanupService(UpstreamSessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }
    
    /**
     * Clean up expired sessions every hour.
     */
    @Scheduled(fixedDelay = 3600000) // 1 hour
    public void cleanupExpiredSessions() {
        try {
            int deletedCount = sessionManager.cleanupExpiredSessions();
            if (deletedCount > 0) {
                logger.info("Cleaned up {} expired upstream sessions", deletedCount);
            }
        } catch (Exception e) {
            logger.error("Failed to cleanup expired upstream sessions", e);
        }
    }
}
