package com.tcrx.upstream.dto;

/**
 * Result of an upstream registration attempt.
 */
public record UpstreamResult(
    UpstreamResultStatus status,
    int httpStatus,
    String bodyMessage
) {
    
    public static UpstreamResult success(int httpStatus, String bodyMessage) {
        return new UpstreamResult(UpstreamResultStatus.SUCCESS, httpStatus, bodyMessage);
    }
    
    public static UpstreamResult retryable(int httpStatus, String bodyMessage) {
        return new UpstreamResult(UpstreamResultStatus.RETRYABLE, httpStatus, bodyMessage);
    }
    
    public static UpstreamResult terminal(int httpStatus, String bodyMessage) {
        return new UpstreamResult(UpstreamResultStatus.TERMINAL, httpStatus, bodyMessage);
    }
    
    public static UpstreamResult timeout(String message) {
        return new UpstreamResult(UpstreamResultStatus.RETRYABLE, 0, message);
    }
    
    public static UpstreamResult networkError(String message) {
        return new UpstreamResult(UpstreamResultStatus.RETRYABLE, 0, message);
    }
}
