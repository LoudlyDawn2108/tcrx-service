package com.tcrx.events.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tcrx.events.dto.JobEvent;
import com.tcrx.events.dto.JobStatusUpdateEvent;
import com.tcrx.events.dto.UserActivityEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Service managing SSE connections and event broadcasting.
 * Maintains per-user isolation and heartbeat functionality.
 */
@Service
public class SseEventService {
    
    private static final Logger logger = LoggerFactory.getLogger(SseEventService.class);
    
    private static final long HEARTBEAT_INTERVAL_MS = 15000; // 15 seconds
    private static final long SSE_TIMEOUT_MS = 300000; // 5 minutes
    
    private final Map<UUID, SseEmitter> userEmitters = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final ScheduledExecutorService heartbeatExecutor;
    
    public SseEventService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        
        // Configure ObjectMapper for Java 8 time support
        this.objectMapper.findAndRegisterModules();
        
        this.heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sse-heartbeat");
            t.setDaemon(true);
            return t;
        });
        
        // Start heartbeat scheduler
        startHeartbeatScheduler();
    }
    
    /**
     * Creates a new SSE emitter for the given user.
     * Only one emitter per user is allowed.
     */
    public SseEmitter createEmitter(UUID userId) {
        logger.info("Creating SSE emitter for user: {}", userId);
        
        // Remove any existing emitter for this user
        removeEmitter(userId);
        
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        userEmitters.put(userId, emitter);
        
        // Set up completion/error handlers
        emitter.onCompletion(() -> {
            logger.debug("SSE emitter completed for user: {}", userId);
            removeEmitter(userId);
        });
        
        emitter.onTimeout(() -> {
            logger.debug("SSE emitter timed out for user: {}", userId);
            removeEmitter(userId);
        });
        
        emitter.onError(throwable -> {
            logger.warn("SSE emitter error for user: {}", userId, throwable);
            removeEmitter(userId);
        });
        
        // Send initial connection confirmation
        try {
            emitter.send(SseEmitter.event()
                .name("connected")
                .data("Connected to job events stream"));
            logger.debug("Sent connection confirmation to user: {}", userId);
        } catch (IOException e) {
            logger.warn("Failed to send connection confirmation to user: {}", userId, e);
            removeEmitter(userId);
        }
        
        return emitter;
    }
    
    /**
     * Broadcasts a job event to the specific user.
     */
    public void broadcastEvent(JobEvent event) {
        UUID userId = event.getUserId();
        sendEventToUser(userId, event.getType(), event);
    }
    
    /**
     * Broadcasts a job status update event to the specific user.
     */
    public void broadcastEvent(JobStatusUpdateEvent event) {
        sendEventToUser(event.userId(), "job-status-update", event);
    }
    
    /**
     * Broadcasts a user activity event to the specific user.
     */
    public void broadcastEvent(UserActivityEvent event) {
        sendEventToUser(event.userId(), "user-activity", event);
    }
    
    /**
     * Sends an event to a specific user.
     */
    private void sendEventToUser(UUID userId, String eventType, Object eventData) {
        SseEmitter emitter = userEmitters.get(userId);
        
        if (emitter == null) {
            logger.trace("No SSE emitter found for user: {}", userId);
            return;
        }
        
        try {
            String data = objectMapper.writeValueAsString(eventData);
            emitter.send(SseEmitter.event()
                .name(eventType)
                .data(data));
            
            logger.debug("Broadcasted {} event to user {}", eventType, userId);
        } catch (IOException e) {
            logger.warn("Failed to send event to user: {}, removing emitter", userId, e);
            removeEmitter(userId);
        } catch (Exception e) {
            logger.error("Error serializing event for user: {}", userId, e);
        }
    }
    
    /**
     * Removes the emitter for a specific user.
     */
    public void removeEmitter(UUID userId) {
        SseEmitter emitter = userEmitters.remove(userId);
        if (emitter != null) {
            try {
                emitter.complete();
            } catch (Exception e) {
                logger.debug("Error completing emitter for user: {}", userId, e);
            }
            logger.debug("Removed SSE emitter for user: {}", userId);
        }
    }
    
    /**
     * Returns the number of active SSE connections.
     */
    public int getActiveConnectionCount() {
        return userEmitters.size();
    }
    
    /**
     * Sends heartbeat comments to all active connections to keep them alive.
     */
    private void sendHeartbeat() {
        if (userEmitters.isEmpty()) {
            return;
        }
        
        logger.trace("Sending heartbeat to {} active SSE connections", userEmitters.size());
        
        userEmitters.entrySet().removeIf(entry -> {
            UUID userId = entry.getKey();
            SseEmitter emitter = entry.getValue();
            
            try {
                emitter.send(SseEmitter.event().comment("heartbeat"));
                return false; // Keep this entry
            } catch (IOException e) {
                logger.debug("Heartbeat failed for user: {}, removing emitter", userId);
                try {
                    emitter.complete();
                } catch (Exception ex) {
                    logger.trace("Error completing emitter during heartbeat cleanup", ex);
                }
                return true; // Remove this entry
            }
        });
    }
    
    /**
     * Starts the heartbeat scheduler.
     */
    private void startHeartbeatScheduler() {
        heartbeatExecutor.scheduleAtFixedRate(
            this::sendHeartbeat,
            HEARTBEAT_INTERVAL_MS,
            HEARTBEAT_INTERVAL_MS,
            TimeUnit.MILLISECONDS
        );
        logger.info("Started SSE heartbeat scheduler with {}ms interval", HEARTBEAT_INTERVAL_MS);
    }
    
    /**
     * Shutdown method to clean up resources.
     */
    public void shutdown() {
        logger.info("Shutting down SSE event service");
        
        // Complete all active emitters
        userEmitters.values().forEach(emitter -> {
            try {
                emitter.complete();
            } catch (Exception e) {
                logger.debug("Error completing emitter during shutdown", e);
            }
        });
        userEmitters.clear();
        
        // Shutdown heartbeat scheduler
        heartbeatExecutor.shutdown();
        try {
            if (!heartbeatExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                heartbeatExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            heartbeatExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
