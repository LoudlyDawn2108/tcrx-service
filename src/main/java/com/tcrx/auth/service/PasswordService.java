package com.tcrx.auth.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PasswordService {
    
    private final BCryptPasswordEncoder encoder;
    
    public PasswordService() {
        this.encoder = new BCryptPasswordEncoder(10);
    }
    
    /**
     * Hashes a plain text password using BCrypt
     */
    public String hashPassword(String plainPassword) {
        return encoder.encode(plainPassword);
    }
    
    /**
     * Verifies a plain text password against a hashed password
     */
    public boolean verifyPassword(String plainPassword, String hashedPassword) {
        return encoder.matches(plainPassword, hashedPassword);
    }
}
