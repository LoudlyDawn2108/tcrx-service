package com.tcrx.upstream.service;

import com.tcrx.dispatcher.service.UpstreamRegistrationService;
import com.tcrx.upstream.dto.UpstreamResult;
import com.tcrx.upstream.dto.UpstreamResultStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("HttpUpstreamRegistrationService Tests")
class HttpUpstreamRegistrationServiceTest {
    
    @Mock
    private UpstreamClient upstreamClient;
    
    private HttpUpstreamRegistrationService registrationService;
    
    private final String testUserId = UUID.randomUUID().toString();
    private final String testCourseSubjectId = "CS101";
    private final String testPeriodId = "2024SP";
    private final long testTimeoutMs = 5000L;
    
    @BeforeEach
    void setUp() {
        registrationService = new HttpUpstreamRegistrationService(upstreamClient);
    }
    
    @Test
    @DisplayName("Should return success result when upstream registration succeeds")
    void shouldReturnSuccessResultWhenUpstreamRegistrationSucceeds() {
        // Given
        UpstreamResult upstreamResult = UpstreamResult.success(200, "Registration successful");
        when(upstreamClient.register(any(UUID.class), eq(testCourseSubjectId), anyString(), anyString(), eq(testPeriodId), eq(testTimeoutMs)))
            .thenReturn(upstreamResult);
        
        // When
        UpstreamRegistrationService.RegistrationResult result = registrationService.register(
            testUserId, testCourseSubjectId, testPeriodId, testTimeoutMs
        );
        
        // Then
        assertThat(result.success()).isTrue();
        assertThat(result.httpStatus()).isEqualTo(200);
        assertThat(result.errorCode()).isNull();
        assertThat(result.message()).contains("Registration successful");
    }
    
    @Test
    @DisplayName("Should return retryable failure when upstream returns retryable error")
    void shouldReturnRetryableFailureWhenUpstreamReturnsRetryableError() {
        // Given
        UpstreamResult upstreamResult = UpstreamResult.retryable(500, "Server temporarily unavailable");
        when(upstreamClient.register(any(UUID.class), eq(testCourseSubjectId), anyString(), anyString(), eq(testPeriodId), eq(testTimeoutMs)))
            .thenReturn(upstreamResult);
        
        // When
        UpstreamRegistrationService.RegistrationResult result = registrationService.register(
            testUserId, testCourseSubjectId, testPeriodId, testTimeoutMs
        );
        
        // Then
        assertThat(result.success()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(500);
        assertThat(result.errorCode()).isEqualTo("RETRYABLE");
        assertThat(result.message()).contains("Server temporarily unavailable");
        assertThat(result.isTerminalFailure()).isFalse();
    }
    
    @Test
    @DisplayName("Should return terminal failure when upstream returns terminal error")
    void shouldReturnTerminalFailureWhenUpstreamReturnsTerminalError() {
        // Given
        UpstreamResult upstreamResult = UpstreamResult.terminal(400, "Invalid course ID");
        when(upstreamClient.register(any(UUID.class), eq(testCourseSubjectId), anyString(), anyString(), eq(testPeriodId), eq(testTimeoutMs)))
            .thenReturn(upstreamResult);
        
        // When
        UpstreamRegistrationService.RegistrationResult result = registrationService.register(
            testUserId, testCourseSubjectId, testPeriodId, testTimeoutMs
        );
        
        // Then
        assertThat(result.success()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(400);
        assertThat(result.errorCode()).isEqualTo("TERMINAL");
        assertThat(result.message()).contains("Invalid course ID");
        assertThat(result.isTerminalFailure()).isTrue();
    }
    
    @Test
    @DisplayName("Should handle invalid user ID format gracefully")
    void shouldHandleInvalidUserIdFormatGracefully() {
        // Given
        String invalidUserId = "not-a-uuid";
        
        // When
        UpstreamRegistrationService.RegistrationResult result = registrationService.register(
            invalidUserId, testCourseSubjectId, testPeriodId, testTimeoutMs
        );
        
        // Then
        assertThat(result.success()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(400);
        assertThat(result.errorCode()).isEqualTo("INVALID_USER_ID");
        assertThat(result.message()).contains("Invalid user ID format");
        assertThat(result.isTerminalFailure()).isTrue();
    }
    
    @Test
    @DisplayName("Should handle unexpected errors gracefully")
    void shouldHandleUnexpectedErrorsGracefully() {
        // Given
        when(upstreamClient.register(any(UUID.class), eq(testCourseSubjectId), anyString(), anyString(), eq(testPeriodId), eq(testTimeoutMs)))
            .thenThrow(new RuntimeException("Unexpected error"));
        
        // When
        UpstreamRegistrationService.RegistrationResult result = registrationService.register(
            testUserId, testCourseSubjectId, testPeriodId, testTimeoutMs
        );
        
        // Then
        assertThat(result.success()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(0);
        assertThat(result.errorCode()).isEqualTo("ERROR");
        assertThat(result.message()).contains("Unexpected error");
    }
}
