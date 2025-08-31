package com.tcrx.auth.service;

import com.tcrx.auth.config.JwtProperties;
import com.tcrx.auth.dto.AuthResponse;
import com.tcrx.auth.dto.LoginRequest;
import com.tcrx.auth.dto.SignupRequest;
import com.tcrx.auth.dto.UserProfile;
import com.tcrx.credits.service.CreditsQueryService;
import com.tcrx.domain.model.CreditLedgerEntry;
import com.tcrx.domain.model.User;
import com.tcrx.domain.repository.CreditLedgerRepository;
import com.tcrx.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    
    @Mock
    private UserRepository userRepository;
    
    @Mock
    private CreditLedgerRepository creditLedgerRepository;
    
    @Mock
    private PasswordService passwordService;
    
    @Mock
    private JwtService jwtService;
    
    @Mock
    private CreditsQueryService creditsQueryService;
    
    private AuthService authService;
    private JwtProperties jwtProperties;
    
    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties("testSecret", 120);
        authService = new AuthService(
                userRepository,
                creditLedgerRepository,
                passwordService,
                jwtService,
                creditsQueryService,
                jwtProperties,
                10 // initialFreeCredits
        );
    }
    
    @Test
    void shouldSignupNewUser() {
        // Given
        SignupRequest request = new SignupRequest("testuser", "password123", null);
        String hashedPassword = "hashedPassword";
        UUID userId = UUID.randomUUID();
        
        User newUser = User.create("testuser", hashedPassword).withCredits(10);
        User savedUser = new User(userId, "testuser", hashedPassword, Instant.now(), 10);
        String token = "jwt.token.here";
        
        when(passwordService.hashPassword("password123")).thenReturn(hashedPassword);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(creditLedgerRepository.save(any(CreditLedgerEntry.class))).thenReturn(mock(CreditLedgerEntry.class));
        when(jwtService.generateToken(userId, "testuser")).thenReturn(token);
        
        // When
        AuthResponse response = authService.signup(request);
        
        // Then
        assertEquals(token, response.accessToken());
        assertEquals(120, response.expiresAtMinutes());
        
        verify(userRepository).save(any(User.class));
        verify(creditLedgerRepository).save(any(CreditLedgerEntry.class));
        verify(jwtService).generateToken(userId, "testuser");
    }
    
    @Test
    void shouldThrowExceptionForDuplicateUsername() {
        // Given
        SignupRequest request = new SignupRequest("existinguser", "password123", null);
        when(passwordService.hashPassword("password123")).thenReturn("hashedPassword");
        when(userRepository.save(any(User.class))).thenThrow(new DuplicateKeyException("Username already exists"));
        
        // When & Then
        assertThrows(AuthService.UsernameAlreadyExistsException.class, () -> 
                authService.signup(request));
    }
    
    @Test
    void shouldLoginWithValidCredentials() {
        // Given
        LoginRequest request = new LoginRequest("testuser", "password123");
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "testuser", "hashedPassword", Instant.now(), 10);
        String token = "jwt.token.here";
        
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        when(passwordService.verifyPassword("password123", "hashedPassword")).thenReturn(true);
        when(jwtService.generateToken(userId, "testuser")).thenReturn(token);
        
        // When
        AuthResponse response = authService.login(request);
        
        // Then
        assertEquals(token, response.accessToken());
        assertEquals(120, response.expiresAtMinutes());
    }
    
    @Test
    void shouldThrowExceptionForInvalidUsername() {
        // Given
        LoginRequest request = new LoginRequest("nonexistent", "password123");
        when(userRepository.findByUsername("nonexistent")).thenReturn(Optional.empty());
        
        // When & Then
        assertThrows(AuthService.InvalidCredentialsException.class, () -> 
                authService.login(request));
    }
    
    @Test
    void shouldThrowExceptionForInvalidPassword() {
        // Given
        LoginRequest request = new LoginRequest("testuser", "wrongpassword");
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "testuser", "hashedPassword", Instant.now(), 10);
        
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        when(passwordService.verifyPassword("wrongpassword", "hashedPassword")).thenReturn(false);
        
        // When & Then
        assertThrows(AuthService.InvalidCredentialsException.class, () -> 
                authService.login(request));
    }
    
    @Test
    void shouldGetUserProfile() {
        // Given
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "testuser", "hashedPassword", Instant.now(), 10);
        
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(creditsQueryService.getCurrentBalance(userId)).thenReturn(25);
        
        // When
        UserProfile profile = authService.getUserProfile(userId);
        
        // Then
        assertEquals(userId, profile.id());
        assertEquals("testuser", profile.username());
        assertEquals(25, profile.credits());
    }
    
    @Test
    void shouldThrowExceptionForNonexistentUser() {
        // Given
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        
        // When & Then
        assertThrows(AuthService.UserNotFoundException.class, () -> 
                authService.getUserProfile(userId));
    }
}
