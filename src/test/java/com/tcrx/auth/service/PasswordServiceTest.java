package com.tcrx.auth.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordServiceTest {
    
    private final PasswordService passwordService = new PasswordService();
    
    @Test
    void shouldHashPassword() {
        String plainPassword = "testpassword123";
        String hashedPassword = passwordService.hashPassword(plainPassword);
        
        assertNotNull(hashedPassword);
        assertNotEquals(plainPassword, hashedPassword);
        assertTrue(hashedPassword.startsWith("$2a$10$"));
    }
    
    @Test
    void shouldVerifyCorrectPassword() {
        String plainPassword = "testpassword123";
        String hashedPassword = passwordService.hashPassword(plainPassword);
        
        assertTrue(passwordService.verifyPassword(plainPassword, hashedPassword));
    }
    
    @Test
    void shouldRejectIncorrectPassword() {
        String plainPassword = "testpassword123";
        String wrongPassword = "wrongpassword";
        String hashedPassword = passwordService.hashPassword(plainPassword);
        
        assertFalse(passwordService.verifyPassword(wrongPassword, hashedPassword));
    }
    
    @Test
    void shouldGenerateDifferentHashesForSamePassword() {
        String plainPassword = "testpassword123";
        String hash1 = passwordService.hashPassword(plainPassword);
        String hash2 = passwordService.hashPassword(plainPassword);
        
        assertNotEquals(hash1, hash2);
        assertTrue(passwordService.verifyPassword(plainPassword, hash1));
        assertTrue(passwordService.verifyPassword(plainPassword, hash2));
    }
}
