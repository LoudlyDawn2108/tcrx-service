package com.tcrx.events.controller;

import com.tcrx.auth.service.AuthenticationRequiredException;
import com.tcrx.auth.service.JwtService;
import com.tcrx.events.service.SseEventService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

/**
 * Controller for Server-Sent Events endpoint.
 * Provides real-time job and attempt updates to authenticated users.
 */
@RestController
@RequestMapping("/api/jobs")
public class SseController {
    
    private static final Logger logger = LoggerFactory.getLogger(SseController.class);
    
    private final SseEventService sseEventService;
    private final JwtService jwtService;
    
    public SseController(SseEventService sseEventService, JwtService jwtService) {
        this.sseEventService = sseEventService;
        this.jwtService = jwtService;
    }
    
    /**
     * SSE endpoint for job events.
     * Requires authentication and provides per-user isolation.
     * 
     * @param request HTTP request containing JWT token
     * @return SseEmitter for streaming events
     */
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(HttpServletRequest request) {
        UUID userId = getUserIdFromRequest(request);
        
        logger.info("SSE connection request from user: {}", userId);
        
        SseEmitter emitter = sseEventService.createEmitter(userId);
        
        logger.debug("Created SSE emitter for user: {}, active connections: {}", 
                    userId, sseEventService.getActiveConnectionCount());
        
        return emitter;
    }
    
    private UUID getUserIdFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                return jwtService.parseToken(token).userId();
            } catch (Exception e) {
                throw new AuthenticationRequiredException("Invalid JWT token");
            }
        }
        throw new AuthenticationRequiredException("No valid JWT token found");
    }
}
