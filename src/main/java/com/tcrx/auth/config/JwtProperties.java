package com.tcrx.auth.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "security.jwt")
@Validated
public record JwtProperties(
    @NotBlank(message = "JWT secret cannot be null or empty")
    String secret,
    
    @Positive(message = "JWT TTL must be positive")
    int ttlMinutes
) {}
