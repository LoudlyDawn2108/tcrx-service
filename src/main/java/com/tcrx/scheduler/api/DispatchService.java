package com.tcrx.scheduler.api;

import java.util.UUID;

/**
 * Public API for scheduler operations.
 * This interface provides controlled access to dispatch operations
 * without exposing internal scheduler implementations.
 */
public interface DispatchService {
    
    /**
     * Submit a job for immediate dispatch.
     */
    void submitForDispatch(UUID jobId);
    
    /**
     * Check if the dispatch channel has capacity.
     */
    boolean hasCapacity();
    
    /**
     * Get current dispatch queue size.
     */
    int getQueueSize();
    
    /**
     * Force dispatch of a specific job (for recovery scenarios).
     */
    void forceDispatch(UUID jobId);
}
