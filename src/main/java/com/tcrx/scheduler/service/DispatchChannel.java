package com.tcrx.scheduler.service;

import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Channel for dispatching job IDs to dispatcher workers.
 * Uses a blocking queue for thread-safe communication between scheduler and dispatcher.
 */
public class DispatchChannel {
    
    private final BlockingQueue<UUID> queue = new LinkedBlockingQueue<>();
    
    /**
     * Adds a job ID to the dispatch queue.
     * This method is non-blocking.
     */
    public void dispatch(UUID jobId) {
        queue.offer(jobId);
    }
    
    /**
     * Takes a job ID from the dispatch queue.
     * This method blocks until a job is available.
     */
    public UUID take() throws InterruptedException {
        return queue.take();
    }
    
    /**
     * Polls for a job ID from the dispatch queue.
     * Returns null if no job is available immediately.
     */
    public UUID poll() {
        return queue.poll();
    }
    
    /**
     * Returns the current size of the dispatch queue.
     */
    public int size() {
        return queue.size();
    }
    
    /**
     * Clears all pending jobs from the queue.
     * Used during shutdown.
     */
    public void clear() {
        queue.clear();
    }
}
