package com.tcrx.infrastructure.web;

import com.tcrx.auth.service.AuthService;
import com.tcrx.infrastructure.web.ErrorResponse;
import com.tcrx.infrastructure.web.GlobalExceptionHandler;
import com.tcrx.jobs.service.JobService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {
    
    @InjectMocks
    private GlobalExceptionHandler globalExceptionHandler;
    
    @Test
    void handleValidationExceptions_ShouldReturnBadRequest() {
        // Given
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);
        FieldError fieldError = new FieldError("object", "field", "Field is required");
        
        when(ex.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(fieldError));
        
        // When
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleValidationExceptions(ex);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().error().code()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getBody().error().message()).isEqualTo("Field is required");
    }
    
    @Test
    void handleUsernameAlreadyExists_ShouldReturnConflict() {
        // Given
        AuthService.UsernameAlreadyExistsException ex = new AuthService.UsernameAlreadyExistsException("Username already exists");
        
        // When
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleUsernameAlreadyExists(ex);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().error().code()).isEqualTo("USERNAME_ALREADY_EXISTS");
        assertThat(response.getBody().error().message()).isEqualTo("Username already exists");
    }
    
    @Test
    void handleInvalidCredentials_ShouldReturnUnauthorized() {
        // Given
        AuthService.InvalidCredentialsException ex = new AuthService.InvalidCredentialsException("Invalid credentials");
        
        // When
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleInvalidCredentials(ex);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().error().code()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(response.getBody().error().message()).isEqualTo("Invalid credentials");
    }
    
    @Test
    void handleInsufficientCredits_ShouldReturnPaymentRequired() {
        // Given
        JobService.InsufficientCreditsException ex = new JobService.InsufficientCreditsException("Insufficient credits");
        
        // When
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleInsufficientCredits(ex);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYMENT_REQUIRED);
        assertThat(response.getBody().error().code()).isEqualTo("INSUFFICIENT_CREDITS");
        assertThat(response.getBody().error().message()).isEqualTo("Insufficient credits");
    }
    
    @Test
    void handleJobNotFound_ShouldReturnNotFound() {
        // Given
        JobService.JobNotFoundException ex = new JobService.JobNotFoundException("Job not found");
        
        // When
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleJobNotFound(ex);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().error().code()).isEqualTo("JOB_NOT_FOUND");
        assertThat(response.getBody().error().message()).isEqualTo("Job not found");
    }
    
    @Test
    void handleAccessDenied_ShouldReturnForbidden() {
        // Given
        AccessDeniedException ex = new AccessDeniedException("Access denied");
        
        // When
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleAccessDenied(ex);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().error().code()).isEqualTo("ACCESS_DENIED");
        assertThat(response.getBody().error().message()).isEqualTo("Access denied");
    }
    
    @Test
    void handleGenericException_ShouldReturnInternalServerError() {
        // Given
        Exception ex = new RuntimeException("Unexpected error");
        
        // When
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleGenericException(ex);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().error().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().error().message()).isEqualTo("An unexpected error occurred");
    }
}
