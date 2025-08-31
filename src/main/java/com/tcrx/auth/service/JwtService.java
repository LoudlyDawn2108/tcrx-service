package com.tcrx.auth.service;

import com.tcrx.auth.config.JwtProperties;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {
    
    private final JwtProperties jwtProperties;
    private final SecretKey signingKey;
    
    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.signingKey = Keys.hmacShaKeyFor(jwtProperties.secret().getBytes());
    }
    
    /**
     * Generates a JWT token for the given user
     */
    public String generateToken(UUID userId, String username, int ttlMinutes) {
        Instant now = Instant.now();
        Instant expiration = now.plusSeconds(ttlMinutes * 60L);
        
        return Jwts.builder()
                .subject(userId.toString())
                .claim("username", username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiration))
                .signWith(signingKey)
                .compact();
    }
    
    /**
     * Generates a JWT token using the default TTL from properties
     */
    public String generateToken(UUID userId, String username) {
        return generateToken(userId, username, jwtProperties.ttlMinutes());
    }
    
    /**
     * Parses and validates a JWT token, returning the principal information
     */
    public JwtPrincipal parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            
            UUID userId = UUID.fromString(claims.getSubject());
            String username = claims.get("username", String.class);
            
            return new JwtPrincipal(userId, username);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException("Invalid JWT token: " + e.getMessage(), e);
        }
    }
    
    /**
     * Validates if a token is still valid (not expired and properly signed)
     */
    public boolean isTokenValid(String token) {
        try {
            parseToken(token);
            return true;
        } catch (InvalidTokenException e) {
            return false;
        }
    }
    
    public record JwtPrincipal(UUID userId, String username) {}
    
    public static class InvalidTokenException extends RuntimeException {
        public InvalidTokenException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
