/**
 * Auth module - Authentication and authorization services.
 * <p>
 * This module handles user authentication, JWT token management, and security configuration.
 * It provides secure endpoints for user login and signup with password hashing.
 * </p>
 * <p>
 * Exported types (public API):
 * - com.tcrx.auth.api.AuthenticationService - Main authentication API
 * - com.tcrx.auth.api.AuthenticationException - Public authentication exception
 * - com.tcrx.auth.model.User - User domain model
 * - AuthResponse - Authentication response DTO
 * - UserProfile - User profile DTO
 * </p>
 * <p>
 * Published events:
 * - UserRegisteredEvent - When a new user registers
 * </p>
 */
@org.springframework.modulith.ApplicationModule(
    allowedDependencies = {"credits", "infrastructure"},
    displayName = "Authentication"
)
package com.tcrx.auth;
