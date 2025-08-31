package com.tcrx.auth.integration;

import com.tcrx.auth.dto.AuthResponse;
import com.tcrx.auth.dto.LoginRequest;
import com.tcrx.auth.dto.SignupRequest;
import com.tcrx.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@Transactional
class AuthIntegrationTest {
    
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("tcrx_test")
            .withUsername("test_user")
            .withPassword("test_password");
    
    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    
    @Autowired
    private AuthService authService;
    
    @Test
    void shouldCompleteSignupLoginFlow() {
        // Test signup with unique username
        String uniqueUsername = "integrationuser" + System.currentTimeMillis();
        SignupRequest signupRequest = new SignupRequest(uniqueUsername, "password123", null);
        
        AuthResponse signupResponse = authService.signup(signupRequest);
        assertNotNull(signupResponse.accessToken());
        assertEquals(30, signupResponse.expiresAtMinutes()); // Test configuration uses 30 minutes
        
        // Test duplicate signup
        assertThrows(AuthService.UsernameAlreadyExistsException.class, () -> 
                authService.signup(signupRequest));
        
        // Test login
        LoginRequest loginRequest = new LoginRequest(uniqueUsername, "password123");
        
        AuthResponse loginResponse = authService.login(loginRequest);
        assertNotNull(loginResponse.accessToken());
        assertEquals(30, loginResponse.expiresAtMinutes()); // Test configuration uses 30 minutes
    }
    
    @Test
    void shouldRejectInvalidLoginCredentials() {
        // Test login with non-existent user
        String nonExistentUser = "nonexistent" + System.currentTimeMillis();
        LoginRequest invalidUserRequest = new LoginRequest(nonExistentUser, "password123");
        
        assertThrows(AuthService.InvalidCredentialsException.class, () -> 
                authService.login(invalidUserRequest));
        
        // Create a user first
        String testUsername = "testuser" + System.currentTimeMillis();
        SignupRequest signupRequest = new SignupRequest(testUsername, "password123", null);
        authService.signup(signupRequest);
        
        // Test login with wrong password
        LoginRequest wrongPasswordRequest = new LoginRequest(testUsername, "wrongpassword");
        
        assertThrows(AuthService.InvalidCredentialsException.class, () -> 
                authService.login(wrongPasswordRequest));
    }
}
