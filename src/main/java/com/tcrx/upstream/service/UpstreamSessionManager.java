package com.tcrx.upstream.service;

import com.tcrx.domain.model.UpstreamSession;
import com.tcrx.domain.model.User;
import com.tcrx.domain.repository.UpstreamSessionRepository;
import com.tcrx.domain.repository.UserRepository;
import com.tcrx.upstream.config.UpstreamProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages upstream sessions, including login and session persistence.
 */
@Service
public class UpstreamSessionManager {
    
    private static final Logger logger = LoggerFactory.getLogger(UpstreamSessionManager.class);
    
    private final UpstreamSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final WebClient webClient;
    private final UpstreamProperties properties;
    
    public UpstreamSessionManager(
            UpstreamSessionRepository sessionRepository,
            UserRepository userRepository,
            WebClient upstreamWebClient,
            UpstreamProperties properties) {
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.webClient = upstreamWebClient;
        this.properties = properties;
    }
    
    /**
     * Get a valid session cookie for the user, performing login if necessary.
     */
    @Transactional
    public Optional<String> getSessionCookie(UUID userId) {
        try {
            // First, check if we have a valid cached session
            Optional<UpstreamSession> existingSession = sessionRepository.findValidSessionByUserId(userId, Instant.now());
            if (existingSession.isPresent()) {
                logger.debug("Using cached session for user {}", userId);
                return Optional.of(existingSession.get().cookie());
            }
            
            // Need to login
            logger.debug("No valid session found for user {}, attempting login", userId);
            return performLogin(userId);
            
        } catch (Exception e) {
            logger.error("Failed to get session for user {}", userId, e);
            return Optional.empty();
        }
    }
    
    /**
     * Invalidate the session for a user (e.g., when receiving 401/403).
     */
    @Transactional
    public void invalidateSession(UUID userId) {
        logger.debug("Invalidating session for user {}", userId);
        sessionRepository.deleteByUserId(userId);
    }
    
    /**
     * Clean up expired sessions.
     */
    @Transactional
    public int cleanupExpiredSessions() {
        logger.debug("Cleaning up expired sessions");
        return sessionRepository.deleteExpiredSessions(Instant.now());
    }
    
    private Optional<String> performLogin(UUID userId) {
        try {
            // Get user credentials
            Optional<User> userOpt = userRepository.findById(userId);
            if (userOpt.isEmpty()) {
                logger.warn("User {} not found for login", userId);
                return Optional.empty();
            }
            
            User user = userOpt.get();
            
            // For MVP, we use the same credentials as the platform user
            // In production, this would use encrypted stored credentials or secure vault
            Map<String, String> loginRequest = Map.of(
                "username", user.username(),
                "password", "dummy_password" // TODO: Implement secure credential storage
            );
            
            // Perform login request
            String response = webClient.post()
                .uri(properties.loginPath())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .bodyValue(loginRequest)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMillis(properties.connectTimeoutMs()))
                .block();
            
            // Extract cookie from response
            // This is a simplified implementation - in reality, you'd parse the Set-Cookie header
            String sessionCookie = extractSessionCookie(response);
            if (sessionCookie != null) {
                // Store session
                Instant expiresAt = Instant.now().plus(Duration.ofMinutes(properties.sessionTtlMinutes()));
                UpstreamSession session = UpstreamSession.create(userId, sessionCookie, expiresAt);
                sessionRepository.save(session);
                
                logger.debug("Successfully logged in user {} and stored session", userId);
                return Optional.of(sessionCookie);
            }
            
            logger.warn("Failed to extract session cookie from login response for user {}", userId);
            return Optional.empty();
            
        } catch (WebClientResponseException e) {
            logger.error("Login failed for user {} with HTTP status {}: {}", userId, e.getStatusCode(), e.getMessage());
            return Optional.empty();
        } catch (Exception e) {
            logger.error("Login error for user {}", userId, e);
            return Optional.empty();
        }
    }
    
    private String extractSessionCookie(String response) {
        // Simplified implementation - in reality, you'd parse the response properly
        // For MVP, assume the response contains a sessionId field
        // This would be replaced with proper cookie parsing from headers
        if (response != null && response.contains("sessionId")) {
            // Mock extraction - replace with actual implementation
            return "JSESSIONID=mock_session_" + System.currentTimeMillis();
        }
        return null;
    }
}
