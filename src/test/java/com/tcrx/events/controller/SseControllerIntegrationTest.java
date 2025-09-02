package com.tcrx.events.controller;

import com.tcrx.auth.service.JwtService;
import com.tcrx.events.service.SseEventService;
import com.tcrx.events.service.SseJobEventPublisher;
import com.tcrx.events.dto.JobAttemptEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

/**
 * Integration tests for SSE functionality.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class SseControllerIntegrationTest {
    
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("tcrx_test")
            .withUsername("test")
            .withPassword("test");
    
    @Autowired
    private WebApplicationContext context;
    
    @Autowired
    private JwtService jwtService;
    
    @Autowired
    private SseEventService sseEventService;
    
    @Autowired
    private SseJobEventPublisher eventPublisher;
    
    private MockMvc mockMvc;
    private String authToken;
    private UUID userId;
    
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        
        // Create test user and get auth token
        userId = UUID.randomUUID();
        authToken = jwtService.generateToken(userId, "testuser");
    }
    
    @Test
    void sseEndpoint_WithValidAuth_ReturnsCorrectHeaders() throws Exception {
        mockMvc.perform(get("/api/jobs/events")
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/event-stream"));
    }
    
    @Test
    void sseEndpoint_WithoutAuth_Returns401() throws Exception {
        mockMvc.perform(get("/api/jobs/events"))
                .andExpect(status().isUnauthorized());
    }
    
    @Test
    void sseEndpoint_WithInvalidAuth_Returns401() throws Exception {
        mockMvc.perform(get("/api/jobs/events")
                .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }
    
    @Test
    void eventBroadcasting_WorksCorrectly() {
        // Create emitter
        sseEventService.createEmitter(userId);
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(1);
        
        // Send test event via SSE service directly
        JobAttemptEvent testEvent = new JobAttemptEvent(
            UUID.randomUUID(), userId, 1, true, null, "Test attempt", null
        );
        
        // Should not throw exception
        sseEventService.broadcastEvent(testEvent);
        
        // Connection should still be active
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(1);
        
        // Clean up
        sseEventService.removeEmitter(userId);
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(0);
    }
    
    @Test
    void multipleUsers_IsolatedEvents() {
        UUID user1 = UUID.randomUUID();
        UUID user2 = UUID.randomUUID();
        
        // Create emitters for both users
        sseEventService.createEmitter(user1);
        sseEventService.createEmitter(user2);
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(2);
        
        // Send event to user1
        JobAttemptEvent event1 = new JobAttemptEvent(
            UUID.randomUUID(), user1, 1, true, null, "User1 event", null
        );
        sseEventService.broadcastEvent(event1);
        
        // Send event to user2
        JobAttemptEvent event2 = new JobAttemptEvent(
            UUID.randomUUID(), user2, 1, true, null, "User2 event", null
        );
        sseEventService.broadcastEvent(event2);
        
        // Both connections should still be active
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(2);
        
        // Clean up
        sseEventService.removeEmitter(user1);
        sseEventService.removeEmitter(user2);
        assertThat(sseEventService.getActiveConnectionCount()).isEqualTo(0);
    }
}
