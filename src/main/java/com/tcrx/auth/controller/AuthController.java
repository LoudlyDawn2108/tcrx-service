package com.tcrx.auth.controller;

import com.tcrx.auth.dto.AuthResponse;
import com.tcrx.auth.dto.LoginRequest;
import com.tcrx.auth.dto.SignupRequest;
import com.tcrx.auth.dto.UserProfile;
import com.tcrx.auth.service.AuthService;
import com.tcrx.auth.service.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for authentication operations.
 * Provides endpoints for user signup, login, and profile retrieval.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    
    private final AuthService authService;
    
    public AuthController(AuthService authService) {
        this.authService = authService;
    }
    
    /**
     * Register a new user account
     * @param request Signup request containing username and password
     * @return Authentication response with JWT token
     */
    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest request) {
        AuthResponse response = authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    /**
     * Authenticate user and return JWT token
     * @param request Login request containing username and password
     * @return Authentication response with JWT token
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }
    
    /**
     * Get current authenticated user's profile
     * @param authentication Spring Security authentication context
     * @return User profile information
     */
    @GetMapping("/me")
    public ResponseEntity<UserProfile> getCurrentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtService.JwtPrincipal principal)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        UserProfile profile = authService.getUserProfile(principal.userId());
        return ResponseEntity.ok(profile);
    }
}
