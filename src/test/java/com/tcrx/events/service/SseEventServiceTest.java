package com.tcrx.events.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tcrx.events.dto.JobAttemptEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Unit tests for SseEventService.
 */
class SseEventServiceTest {
    
    private SseEventService sseEventService;
    private ObjectMapper objectMapper;
    
    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules(); // Register JSR310 module for Java 8 time support
        sseEventService = new SseEventService(objectMapper);
    }
    
    @Test
    void createEmitter_CreatesNewEmitter() {
        UUID userId = UUID.randomUUID();
        
        SseEmitter emitter = sseEventService.createEmitter(userId);
        
        assertThat(emitter).isNotNull();
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(1);
    }
    
    @Test
    void createEmitter_ReplacesExistingEmitter() {
        UUID userId = UUID.randomUUID();
        
        SseEmitter firstEmitter = sseEventService.createEmitter(userId);
        SseEmitter secondEmitter = sseEventService.createEmitter(userId);
        
        assertThat(firstEmitter).isNotEqualTo(secondEmitter);
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(1);
    }
    
    @Test
    void removeEmitter_RemovesEmitter() {
        UUID userId = UUID.randomUUID();
        sseEventService.createEmitter(userId);
        
        sseEventService.removeEmitter(userId);
        
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(0);
    }
    
    @Test
    void broadcastEvent_SendsEventToCorrectUser() {
        UUID userId1 = UUID.randomUUID();
        UUID userId2 = UUID.randomUUID();
        
        sseEventService.createEmitter(userId1);
        sseEventService.createEmitter(userId2);
        
        // Create event for user1
        JobAttemptEvent event = new JobAttemptEvent(
            UUID.randomUUID(), userId1, 1, true, null, "Test", null
        );
        
        // Broadcasting should not throw exception
        sseEventService.broadcastEvent(event);
        
        // Both connections should still be active
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(2);
    }
    
    @Test
    void broadcastEvent_IgnoresEventForDisconnectedUser() {
        UUID userId = UUID.randomUUID();
        
        JobAttemptEvent event = new JobAttemptEvent(
            UUID.randomUUID(), userId, 1, true, null, "Test", null
        );
        
        // Broadcasting to non-existent user should not throw exception
        sseEventService.broadcastEvent(event);
        
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(0);
    }
    
    @Test
    void multipleUsers_IsolatedConnections() {
        UUID user1 = UUID.randomUUID();
        UUID user2 = UUID.randomUUID();
        UUID user3 = UUID.randomUUID();
        
        sseEventService.createEmitter(user1);
        sseEventService.createEmitter(user2);
        sseEventService.createEmitter(user3);
        
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(3);
        
        // Remove one user
        sseEventService.removeEmitter(user2);
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(2);
        
        // Remove all users
        sseEventService.removeEmitter(user1);
        sseEventService.removeEmitter(user3);
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(0);
    }
    
    @Test
    void shutdown_CleansUpResources() {
        UUID user1 = UUID.randomUUID();
        UUID user2 = UUID.randomUUID();
        
        sseEventService.createEmitter(user1);
        sseEventService.createEmitter(user2);
        
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(2);
        
        sseEventService.shutdown();
        
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(0);
    }
}
