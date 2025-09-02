package com.tcrx.auth.service;

import com.tcrx.auth.api.AuthenticationException;
import com.tcrx.auth.api.AuthenticationService;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Implementation of the public AuthenticationService API.
 * This facade delegates to internal auth services while maintaining module boundaries.
 */
@Service
public class AuthenticationServiceImpl implements AuthenticationService {
    
    private final JwtService jwtService;
    
    public AuthenticationServiceImpl(JwtService jwtService) {
        this.jwtService = jwtService;
    }
    
    @Override
    public UUID extractUserFromToken(String jwtToken) {
        try {
            return jwtService.parseToken(jwtToken).userId();
        } catch (Exception e) {
            throw new AuthenticationException("Invalid JWT token: " + e.getMessage(), e);
        }
    }
    
    @Override
    public UUID extractUserFromAuthHeader(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new AuthenticationException("No valid JWT token found in Authorization header");
        }
        
        String token = authorizationHeader.substring(7);
        return extractUserFromToken(token);
    }
}
