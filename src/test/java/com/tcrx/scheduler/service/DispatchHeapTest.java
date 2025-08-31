package com.tcrx.scheduler.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DispatchHeapTest {

    @Test
    void shouldAddAndRetrieveJobsInStartTimeOrder() {
        DispatchHeap heap = new DispatchHeap();
        
        Instant now = Instant.now();
        UUID job1 = UUID.randomUUID();
        UUID job2 = UUID.randomUUID();
        UUID job3 = UUID.randomUUID();
        
        // Add jobs in reverse chronological order
        heap.add(job3, now.plusSeconds(30));
        heap.add(job1, now.plusSeconds(10));
        heap.add(job2, now.plusSeconds(20));
        
        assertThat(heap.size()).isEqualTo(3);
        
        // Should return jobs in chronological order
        DispatchHeap.ScheduledJob first = heap.poll();
        assertThat(first.jobId()).isEqualTo(job1);
        assertThat(first.startAt()).isEqualTo(now.plusSeconds(10));
        
        DispatchHeap.ScheduledJob second = heap.poll();
        assertThat(second.jobId()).isEqualTo(job2);
        assertThat(second.startAt()).isEqualTo(now.plusSeconds(20));
        
        DispatchHeap.ScheduledJob third = heap.poll();
        assertThat(third.jobId()).isEqualTo(job3);
        assertThat(third.startAt()).isEqualTo(now.plusSeconds(30));
        
        assertThat(heap.size()).isEqualTo(0);
        assertThat(heap.poll()).isNull();
    }
    
    @Test
    void shouldPeekWithoutRemoving() {
        DispatchHeap heap = new DispatchHeap();
        
        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        
        heap.add(jobId, now);
        
        DispatchHeap.ScheduledJob peeked = heap.peek();
        assertThat(peeked.jobId()).isEqualTo(jobId);
        assertThat(heap.size()).isEqualTo(1);
        
        DispatchHeap.ScheduledJob polled = heap.poll();
        assertThat(polled.jobId()).isEqualTo(jobId);
        assertThat(heap.size()).isEqualTo(0);
    }
    
    @Test
    void shouldHandleEmptyHeap() {
        DispatchHeap heap = new DispatchHeap();
        
        assertThat(heap.isEmpty()).isTrue();
        assertThat(heap.size()).isEqualTo(0);
        assertThat(heap.peek()).isNull();
        assertThat(heap.poll()).isNull();
    }
    
    @Test
    void shouldClearAllJobs() {
        DispatchHeap heap = new DispatchHeap();
        
        Instant now = Instant.now();
        heap.add(UUID.randomUUID(), now);
        heap.add(UUID.randomUUID(), now.plusSeconds(10));
        heap.add(UUID.randomUUID(), now.plusSeconds(20));
        
        assertThat(heap.size()).isEqualTo(3);
        
        heap.clear();
        
        assertThat(heap.size()).isEqualTo(0);
        assertThat(heap.isEmpty()).isTrue();
        assertThat(heap.peek()).isNull();
    }
    
    @Test
    void shouldHandleJobsWithSameStartTime() {
        DispatchHeap heap = new DispatchHeap();
        
        Instant sameTime = Instant.now();
        UUID job1 = UUID.randomUUID();
        UUID job2 = UUID.randomUUID();
        
        heap.add(job1, sameTime);
        heap.add(job2, sameTime);
        
        assertThat(heap.size()).isEqualTo(2);
        
        DispatchHeap.ScheduledJob first = heap.poll();
        DispatchHeap.ScheduledJob second = heap.poll();
        
        // Both should have the same start time
        assertThat(first.startAt()).isEqualTo(sameTime);
        assertThat(second.startAt()).isEqualTo(sameTime);
        
        // Should get both jobs back (order not guaranteed for same timestamp)
        assertThat(first.jobId()).isIn(job1, job2);
        assertThat(second.jobId()).isIn(job1, job2);
        assertThat(first.jobId()).isNotEqualTo(second.jobId());
    }
}
