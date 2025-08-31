package com.tcrx.auth.dto;

public record AuthResponse(
    String accessToken,
    int expiresAtMinutes
) {}
