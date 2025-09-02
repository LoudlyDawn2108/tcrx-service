package com.tcrx.auth.api;

import java.util.UUID;

/**
 * Public API for authentication operations.
 * This is the exposed interface for other modules to use auth services.
 */
public interface AuthenticationService {
    
    /**
     * Extract and validate user ID from JWT token.
     * @param jwtToken The JWT token
     * @return User ID if token is valid
     * @throws AuthenticationException if token is invalid or missing
     */
    UUID extractUserFromToken(String jwtToken);
    
    /**
     * Extract user ID from Authorization header.
     * @param authorizationHeader The Authorization header (Bearer token)
     * @return User ID if token is valid
     * @throws AuthenticationException if token is invalid or missing
     */
    UUID extractUserFromAuthHeader(String authorizationHeader);
}
