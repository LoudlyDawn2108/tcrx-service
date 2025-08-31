package com.tcrx.auth.service;

import com.tcrx.auth.config.JwtProperties;
import com.tcrx.auth.dto.AuthResponse;
import com.tcrx.auth.dto.LoginRequest;
import com.tcrx.auth.dto.SignupRequest;
import com.tcrx.auth.dto.UserProfile;
import com.tcrx.credits.config.PricingProperties;
import com.tcrx.credits.service.CreditLedger;
import com.tcrx.domain.model.User;
import com.tcrx.domain.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class AuthService {
    
    private final UserRepository userRepository;
    private final PasswordService passwordService;
    private final JwtService jwtService;
    private final CreditLedger creditLedger;
    private final JwtProperties jwtProperties;
    private final PricingProperties pricingProperties;
    
    public AuthService(UserRepository userRepository,
                      PasswordService passwordService,
                      JwtService jwtService,
                      CreditLedger creditLedger,
                      JwtProperties jwtProperties,
                      PricingProperties pricingProperties) {
        this.userRepository = userRepository;
        this.passwordService = passwordService;
        this.jwtService = jwtService;
        this.creditLedger = creditLedger;
        this.jwtProperties = jwtProperties;
        this.pricingProperties = pricingProperties;
    }
    
    /**
     * Registers a new user with initial free credits
     */
    public AuthResponse signup(SignupRequest request) {
        try {
            if (userRepository.existsByUsername(request.username())) {
                throw new DuplicateKeyException("");
            }
            // Hash password
            String passwordHash = passwordService.hashPassword(request.password());
            
            // Create user with initial credits
            User user = User.create(request.username(), passwordHash)
                    .withCredits(pricingProperties.initialFreeCredits());
            
            User savedUser = userRepository.save(user);
            
            // Grant initial credits using CreditLedger
            creditLedger.grant(savedUser.getId(), pricingProperties.initialFreeCredits(), "INITIAL_GRANT");
            
            // Generate JWT token
            String token = jwtService.generateToken(savedUser.getId(), savedUser.username());
            
            return new AuthResponse(token, jwtProperties.ttlMinutes());
            
        } catch (DuplicateKeyException e) {
            throw new UsernameAlreadyExistsException("Username '" + request.username() + "' is already taken");
        }
    }
    
    /**
     * Authenticates a user and returns a JWT token
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid username or password"));
        
        if (!passwordService.verifyPassword(request.password(), user.passwordHash())) {
            throw new InvalidCredentialsException("Invalid username or password");
        }
        
        String token = jwtService.generateToken(user.getId(), user.username());
        return new AuthResponse(token, jwtProperties.ttlMinutes());
    }
    
    /**
     * Gets user profile information
     */
    @Transactional(readOnly = true)
    public UserProfile getUserProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        
        long currentCredits = creditLedger.balance(userId);
        
        return new UserProfile(user.getId(), user.username(), (int) currentCredits);
    }
    
    public static class UsernameAlreadyExistsException extends RuntimeException {
        public UsernameAlreadyExistsException(String message) {
            super(message);
        }
    }
    
    public static class InvalidCredentialsException extends RuntimeException {
        public InvalidCredentialsException(String message) {
            super(message);
        }
    }
    
    public static class UserNotFoundException extends RuntimeException {
        public UserNotFoundException(String message) {
            super(message);
        }
    }
}
