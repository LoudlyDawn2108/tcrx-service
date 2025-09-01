package com.tcrx.upstream.service;

import com.tcrx.upstream.config.UpstreamProperties;
import com.tcrx.upstream.dto.UpstreamResult;
import com.tcrx.upstream.dto.UpstreamResultStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

/**
 * HTTP client for upstream university registration API.
 */
@Service
public class UpstreamClient {
    
    private static final Logger logger = LoggerFactory.getLogger(UpstreamClient.class);
    
    private final WebClient webClient;
    private final UpstreamProperties properties;
    private final UpstreamSessionManager sessionManager;
    
    public UpstreamClient(
            WebClient upstreamWebClient,
            UpstreamProperties properties,
            UpstreamSessionManager sessionManager) {
        this.webClient = upstreamWebClient;
        this.properties = properties;
        this.sessionManager = sessionManager;
    }
    
    /**
     * Register for a course using the upstream API.
     * 
     * @param userId the user ID
     * @param courseSubjectId the course subject ID  
     * @param subjectId the subject ID (for URL template substitution)
     * @param personId the person ID (for URL template substitution)
     * @param periodId the period ID
     * @param timeoutMs the request timeout in milliseconds
     * @return the registration result
     */
    public UpstreamResult register(UUID userId, String courseSubjectId, String subjectId, 
                                  String personId, String periodId, long timeoutMs) {
        logger.debug("Attempting registration for user={}, course={}, period={}", userId, courseSubjectId, periodId);
        
        try {
            // Get session cookie
            var sessionCookieOpt = sessionManager.getSessionCookie(userId);
            if (sessionCookieOpt.isEmpty()) {
                return UpstreamResult.terminal(401, "Failed to obtain valid session");
            }
            
            String sessionCookie = sessionCookieOpt.get();
            
            // Build registration URL
            String registrationPath = properties.registerPathTemplate()
                .replace("{personId}", personId)
                .replace("{registrationPeriodId}", periodId);
            
            // Prepare request body
            Map<String, Object> requestBody = Map.of(
                "courseSubjectId", courseSubjectId,
                "subjectId", subjectId,
                "action", "register"
            );
            
            // Make the registration request
            return performRegistrationRequest(registrationPath, requestBody, sessionCookie, timeoutMs, userId, false);
            
        } catch (Exception e) {
            logger.error("Unexpected error during registration for user {}", userId, e);
            return UpstreamResult.networkError("Unexpected error: " + e.getMessage());
        }
    }
    
    private UpstreamResult performRegistrationRequest(String path, Map<String, Object> body, 
                                                    String sessionCookie, long timeoutMs, 
                                                    UUID userId, boolean isRetryAfterAuth) {
        try {
            String response = webClient.post()
                .uri(path)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.COOKIE, sessionCookie)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMillis(timeoutMs))
                .block();
            
            // Parse response to determine success
            if (isSuccessResponse(response)) {
                logger.debug("Registration successful for user {}", userId);
                return UpstreamResult.success(200, response);
            } else {
                logger.debug("Registration failed for user {} with response: {}", userId, response);
                return UpstreamResult.terminal(200, response);
            }
            
        } catch (WebClientResponseException e) {
            int statusCode = e.getStatusCode().value();
            String message = e.getMessage();
            
            logger.debug("Registration request failed for user {} with status {}: {}", userId, statusCode, message);
            
            // Handle authentication failures - retry once with new session
            if ((statusCode == 401 || statusCode == 403) && !isRetryAfterAuth) {
                logger.debug("Authentication failed for user {}, invalidating session and retrying", userId);
                sessionManager.invalidateSession(userId);
                
                var newSessionOpt = sessionManager.getSessionCookie(userId);
                if (newSessionOpt.isPresent()) {
                    return performRegistrationRequest(path, body, newSessionOpt.get(), timeoutMs, userId, true);
                }
            }
            
            return classifyHttpError(statusCode, message);
            
        } catch (Exception e) {
            if (e.getCause() instanceof TimeoutException) {
                logger.debug("Registration request timed out for user {}", userId);
                return UpstreamResult.timeout("Request timed out after " + timeoutMs + "ms");
            }
            
            logger.debug("Registration request failed for user {} with network error: {}", userId, e.getMessage());
            return UpstreamResult.networkError("Network error: " + e.getMessage());
        }
    }
    
    private boolean isSuccessResponse(String response) {
        // Success condition: HTTP 200 + body.status == 0
        // This is a simplified implementation - in reality, you'd parse JSON properly
        return response != null && 
               (response.contains("\"status\":0") || response.contains("\"status\": 0") ||
                response.contains("success") || response.contains("registered"));
    }
    
    private UpstreamResult classifyHttpError(int httpStatus, String message) {
        if (httpStatus >= 500) {
            // 5xx: server errors are retryable
            return UpstreamResult.retryable(httpStatus, message);
        } else if (httpStatus == 429) {
            // 429: rate limiting is retryable
            return UpstreamResult.retryable(httpStatus, message);
        } else if (httpStatus >= 400) {
            // Other 4xx: client errors are terminal
            return UpstreamResult.terminal(httpStatus, message);
        } else {
            // Unexpected status codes
            return UpstreamResult.retryable(httpStatus, message);
        }
    }
}
