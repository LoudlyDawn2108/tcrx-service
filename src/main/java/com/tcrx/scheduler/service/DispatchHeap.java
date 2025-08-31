package com.tcrx.scheduler.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe min-heap for dispatching jobs at their exact start time.
 * Jobs are ordered by start_at timestamp for precise scheduling.
 */
public class DispatchHeap {
    
    private final PriorityQueue<ScheduledJob> heap;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    
    public DispatchHeap() {
        this.heap = new PriorityQueue<>(Comparator.comparing(ScheduledJob::startAt));
    }
    
    /**
     * Adds a job to the heap for scheduling.
     */
    public void add(UUID jobId, Instant startAt) {
        lock.writeLock().lock();
        try {
            heap.offer(new ScheduledJob(jobId, startAt));
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Peeks at the earliest job without removing it.
     * Returns null if heap is empty.
     */
    public ScheduledJob peek() {
        lock.readLock().lock();
        try {
            return heap.peek();
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Removes and returns the earliest job.
     * Returns null if heap is empty.
     */
    public ScheduledJob poll() {
        lock.writeLock().lock();
        try {
            return heap.poll();
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Returns the current size of the heap.
     */
    public int size() {
        lock.readLock().lock();
        try {
            return heap.size();
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Clears all jobs from the heap.
     */
    public void clear() {
        lock.writeLock().lock();
        try {
            heap.clear();
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Returns true if the heap is empty.
     */
    public boolean isEmpty() {
        lock.readLock().lock();
        try {
            return heap.isEmpty();
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Represents a job scheduled for dispatch.
     */
    public record ScheduledJob(UUID jobId, Instant startAt) {
        public ScheduledJob {
            Objects.requireNonNull(jobId, "jobId cannot be null");
            Objects.requireNonNull(startAt, "startAt cannot be null");
        }
    }
}
