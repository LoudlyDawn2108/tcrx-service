package com.tcrx.scheduler.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Service for managing PostgreSQL advisory locks for scheduler leadership.
 */
@Service
public class AdvisoryLockService {
    
    private static final Logger logger = LoggerFactory.getLogger(AdvisoryLockService.class);
    
    // Fixed lock key for scheduler leadership
    private static final long SCHEDULER_LOCK_KEY = 424242L;
    
    private final JdbcTemplate jdbcTemplate;
    
    public AdvisoryLockService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    
    /**
     * Attempts to acquire the scheduler leadership lock.
     * Returns true if the lock was acquired, false otherwise.
     * This is a non-blocking operation.
     */
    public boolean tryAcquireSchedulerLock() {
        try {
            Boolean result = jdbcTemplate.queryForObject(
                "SELECT pg_try_advisory_lock(?)", 
                Boolean.class, 
                SCHEDULER_LOCK_KEY
            );
            
            boolean acquired = Boolean.TRUE.equals(result);
            if (acquired) {
                logger.debug("Acquired scheduler leadership lock");
            } else {
                logger.trace("Failed to acquire scheduler leadership lock - another instance is leader");
            }
            
            return acquired;
        } catch (Exception e) {
            logger.warn("Error attempting to acquire scheduler lock", e);
            return false;
        }
    }
    
    /**
     * Releases the scheduler leadership lock.
     * Returns true if the lock was held and released, false otherwise.
     */
    public boolean releaseSchedulerLock() {
        try {
            Boolean result = jdbcTemplate.queryForObject(
                "SELECT pg_advisory_unlock(?)", 
                Boolean.class, 
                SCHEDULER_LOCK_KEY
            );
            
            boolean released = Boolean.TRUE.equals(result);
            if (released) {
                logger.debug("Released scheduler leadership lock");
            } else {
                logger.warn("Attempted to release scheduler lock but it was not held by this session");
            }
            
            return released;
        } catch (Exception e) {
            logger.warn("Error attempting to release scheduler lock", e);
            return false;
        }
    }
    
    /**
     * Checks if the current session holds the scheduler lock.
     */
    public boolean isSchedulerLockHeld() {
        try {
            // Query pg_locks to see if we hold the advisory lock
            Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_locks WHERE locktype = 'advisory' AND objid = ? AND pid = pg_backend_pid()",
                Integer.class,
                SCHEDULER_LOCK_KEY
            );
            
            return count != null && count > 0;
        } catch (Exception e) {
            logger.warn("Error checking scheduler lock status", e);
            return false;
        }
    }
}
