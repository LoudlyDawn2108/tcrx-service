package com.tcrx.upstream.service;

import com.tcrx.upstream.dto.UpstreamResult;
import com.tcrx.upstream.dto.UpstreamResultStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UpstreamResult Tests")
class UpstreamResultTest {
    
    @Test
    @DisplayName("Should create success result")
    void shouldCreateSuccessResult() {
        UpstreamResult result = UpstreamResult.success(200, "OK");
        
        assertThat(result.status()).isEqualTo(UpstreamResultStatus.SUCCESS);
        assertThat(result.httpStatus()).isEqualTo(200);
        assertThat(result.bodyMessage()).isEqualTo("OK");
    }
    
    @Test
    @DisplayName("Should create retryable result")
    void shouldCreateRetryableResult() {
        UpstreamResult result = UpstreamResult.retryable(500, "Server Error");
        
        assertThat(result.status()).isEqualTo(UpstreamResultStatus.RETRYABLE);
        assertThat(result.httpStatus()).isEqualTo(500);
        assertThat(result.bodyMessage()).isEqualTo("Server Error");
    }
    
    @Test
    @DisplayName("Should create terminal result")
    void shouldCreateTerminalResult() {
        UpstreamResult result = UpstreamResult.terminal(400, "Bad Request");
        
        assertThat(result.status()).isEqualTo(UpstreamResultStatus.TERMINAL);
        assertThat(result.httpStatus()).isEqualTo(400);
        assertThat(result.bodyMessage()).isEqualTo("Bad Request");
    }
    
    @Test
    @DisplayName("Should create timeout result")
    void shouldCreateTimeoutResult() {
        UpstreamResult result = UpstreamResult.timeout("Request timed out");
        
        assertThat(result.status()).isEqualTo(UpstreamResultStatus.RETRYABLE);
        assertThat(result.httpStatus()).isEqualTo(0);
        assertThat(result.bodyMessage()).isEqualTo("Request timed out");
    }
    
    @Test
    @DisplayName("Should create network error result")
    void shouldCreateNetworkErrorResult() {
        UpstreamResult result = UpstreamResult.networkError("Connection failed");
        
        assertThat(result.status()).isEqualTo(UpstreamResultStatus.RETRYABLE);
        assertThat(result.httpStatus()).isEqualTo(0);
        assertThat(result.bodyMessage()).isEqualTo("Connection failed");
    }
}
