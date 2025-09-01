package com.tcrx.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Standard error response format for all API endpoints
 */
public record ErrorResponse(
    @JsonProperty("error") Error error
) {
    
    public record Error(
        @JsonProperty("code") String code,
        @JsonProperty("message") String message
    ) {}
    
    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(new Error(code, message));
    }
}
