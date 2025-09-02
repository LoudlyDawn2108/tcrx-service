/**
 * Auth module - Authentication and authorization services.
 * <p>
 * This module handles user authentication, JWT token management, and security configuration.
 * It provides secure endpoints for user login and signup with password hashing.
 * </p>
 * <p>
 * Exported types:
 * - AuthService - Main authentication service
 * - JwtService - JWT token creation and validation
 * - UserProfile - User profile DTO
 * - AuthResponse - Authentication response DTO
 * </p>
 * <p>
 * Published events:
 * - UserRegisteredEvent - When a new user registers
 * </p>
 */
package com.tcrx.auth;
