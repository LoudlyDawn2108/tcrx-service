package com.tcrx.auth.dto;

import java.util.UUID;

public record UserProfile(
    UUID id,
    String username,
    int credits
) {}
