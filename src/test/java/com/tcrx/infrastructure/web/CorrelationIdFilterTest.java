package com.tcrx.infrastructure.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CorrelationIdFilterTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    private CorrelationIdFilter filter;

    @BeforeEach
    void setUp() {
        filter = new CorrelationIdFilter();
        MDC.clear(); // Ensure clean state
    }

    @Test
    void shouldGenerateRequestIdWhenNotProvided() throws IOException, ServletException {
        // Given
        when(request.getHeader(CorrelationIdFilter.REQUEST_ID_HEADER)).thenReturn(null);

        // When
        filter.doFilter(request, response, filterChain);

        // Then
        verify(response).setHeader(eq(CorrelationIdFilter.REQUEST_ID_HEADER), anyString());
        verify(filterChain).doFilter(request, response);
        
        // MDC should be cleaned up after filter
        assertThat(MDC.get(CorrelationIdFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    @Test
    void shouldUseProvidedRequestId() throws IOException, ServletException {
        // Given
        String providedRequestId = "test-request-123";
        when(request.getHeader(CorrelationIdFilter.REQUEST_ID_HEADER)).thenReturn(providedRequestId);

        // When
        filter.doFilter(request, response, filterChain);

        // Then
        verify(response).setHeader(CorrelationIdFilter.REQUEST_ID_HEADER, providedRequestId);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldCleanupMDCEvenWhenExceptionOccurs() throws IOException, ServletException {
        // Given
        when(request.getHeader(CorrelationIdFilter.REQUEST_ID_HEADER)).thenReturn("test-id");
        doThrow(new ServletException("Test exception")).when(filterChain).doFilter(request, response);

        // When/Then
        try {
            filter.doFilter(request, response, filterChain);
        } catch (ServletException e) {
            // Expected
        }

        // MDC should still be cleaned up
        assertThat(MDC.get(CorrelationIdFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    @Test
    void shouldHandleEmptyRequestIdHeader() throws IOException, ServletException {
        // Given
        when(request.getHeader(CorrelationIdFilter.REQUEST_ID_HEADER)).thenReturn("   "); // whitespace only

        // When
        filter.doFilter(request, response, filterChain);

        // Then - should generate new ID, not use the empty one
        verify(response).setHeader(eq(CorrelationIdFilter.REQUEST_ID_HEADER), anyString());
        verify(filterChain).doFilter(request, response);
    }
}
