package com.tcrx.scheduler.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DispatchChannelTest {

    @Test
    void shouldDispatchAndTakeJobs() throws InterruptedException {
        DispatchChannel channel = new DispatchChannel();
        
        UUID jobId = UUID.randomUUID();
        channel.dispatch(jobId);
        
        assertThat(channel.size()).isEqualTo(1);
        
        UUID retrievedJobId = channel.take();
        assertThat(retrievedJobId).isEqualTo(jobId);
        assertThat(channel.size()).isEqualTo(0);
    }
    
    @Test
    void shouldPollForJobs() {
        DispatchChannel channel = new DispatchChannel();
        
        // Poll empty channel should return null
        UUID result = channel.poll();
        assertThat(result).isNull();
        
        UUID jobId = UUID.randomUUID();
        channel.dispatch(jobId);
        
        UUID retrievedJobId = channel.poll();
        assertThat(retrievedJobId).isEqualTo(jobId);
        assertThat(channel.size()).isEqualTo(0);
    }
    
    @Test
    void shouldMaintainFifoOrder() throws InterruptedException {
        DispatchChannel channel = new DispatchChannel();
        
        UUID job1 = UUID.randomUUID();
        UUID job2 = UUID.randomUUID();
        UUID job3 = UUID.randomUUID();
        
        channel.dispatch(job1);
        channel.dispatch(job2);
        channel.dispatch(job3);
        
        assertThat(channel.size()).isEqualTo(3);
        
        assertThat(channel.take()).isEqualTo(job1);
        assertThat(channel.take()).isEqualTo(job2);
        assertThat(channel.take()).isEqualTo(job3);
        
        assertThat(channel.size()).isEqualTo(0);
    }
    
    @Test
    void shouldClearAllJobs() {
        DispatchChannel channel = new DispatchChannel();
        
        channel.dispatch(UUID.randomUUID());
        channel.dispatch(UUID.randomUUID());
        channel.dispatch(UUID.randomUUID());
        
        assertThat(channel.size()).isEqualTo(3);
        
        channel.clear();
        
        assertThat(channel.size()).isEqualTo(0);
        assertThat(channel.poll()).isNull();
    }
    
    @Test
    void shouldHandleMultipleDispatchesOfSameJob() throws InterruptedException {
        DispatchChannel channel = new DispatchChannel();
        
        UUID jobId = UUID.randomUUID();
        channel.dispatch(jobId);
        channel.dispatch(jobId); // Duplicate dispatch
        
        assertThat(channel.size()).isEqualTo(2);
        
        assertThat(channel.take()).isEqualTo(jobId);
        assertThat(channel.take()).isEqualTo(jobId);
        assertThat(channel.size()).isEqualTo(0);
    }
}
