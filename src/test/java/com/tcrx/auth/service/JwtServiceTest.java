package com.tcrx.auth.service;

import com.tcrx.auth.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    
    private JwtService jwtService;
    
    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties("mySecretKeyThatIsAtLeast256BitsLongToSatisfyTheJWTLibraryRequirements1234567890", 120);
        jwtService = new JwtService(jwtProperties);
    }
    
    @Test
    void shouldGenerateAndParseToken() {
        UUID userId = UUID.randomUUID();
        String username = "testuser";
        
        String token = jwtService.generateToken(userId, username);
        assertNotNull(token);
        
        JwtService.JwtPrincipal principal = jwtService.parseToken(token);
        assertEquals(userId, principal.userId());
        assertEquals(username, principal.username());
    }
    
    @Test
    void shouldGenerateTokenWithCustomTtl() {
        UUID userId = UUID.randomUUID();
        String username = "testuser";
        int customTtl = 60;
        
        String token = jwtService.generateToken(userId, username, customTtl);
        assertNotNull(token);
        
        JwtService.JwtPrincipal principal = jwtService.parseToken(token);
        assertEquals(userId, principal.userId());
        assertEquals(username, principal.username());
    }
    
    @Test
    void shouldValidateValidToken() {
        UUID userId = UUID.randomUUID();
        String username = "testuser";
        
        String token = jwtService.generateToken(userId, username);
        assertTrue(jwtService.isTokenValid(token));
    }
    
    @Test
    void shouldRejectInvalidToken() {
        String invalidToken = "invalid.jwt.token";
        assertFalse(jwtService.isTokenValid(invalidToken));
    }
    
    @Test
    void shouldRejectMalformedToken() {
        String malformedToken = "not-a-jwt-token";
        assertThrows(JwtService.InvalidTokenException.class, () -> 
                jwtService.parseToken(malformedToken));
    }
    
    @Test
    void shouldRejectEmptyToken() {
        assertThrows(JwtService.InvalidTokenException.class, () -> 
                jwtService.parseToken(""));
    }
}
