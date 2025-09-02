package com.tcrx.infrastructure.metrics;

import com.tcrx.auth.service.JwtService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MetricsController.class)
@ContextConfiguration(classes = {MetricsControllerTest.TestConfig.class, MetricsController.class})
class MetricsControllerTest {

    @Configuration
    static class TestConfig {
        @Bean
        public MetricsService metricsService() {
            return new MetricsService(new SimpleMeterRegistry());
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @Autowired
    private MetricsService metricsService;

    @BeforeEach
    void setUp() {
        // Pre-populate some metrics
        metricsService.recordJobSubmitted();
        metricsService.recordJobSubmitted();
        metricsService.recordJobSucceeded();
        metricsService.recordAttemptStarted();
        metricsService.recordAttemptStarted();
        metricsService.recordAttemptSuccess(java.time.Duration.ofMillis(100));
    }

    @Test
    @WithMockUser
    void shouldReturnMetricsSummaryForAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/api/metrics/summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.jobs.submitted").value(2.0))
                .andExpect(jsonPath("$.jobs.succeeded").value(1.0))
                .andExpect(jsonPath("$.jobs.failed").value(0.0))
                .andExpect(jsonPath("$.jobs.active").value(0))
                .andExpect(jsonPath("$.jobs.successRate").value(50.0))
                .andExpect(jsonPath("$.attempts.total").value(2.0))
                .andExpect(jsonPath("$.attempts.success").value(1.0))
                .andExpect(jsonPath("$.attempts.failure").value(0.0))
                .andExpect(jsonPath("$.attempts.successRate").value(50.0))
                .andExpect(jsonPath("$.queue.depth").value(0));
    }

    @Test
    void shouldReturnUnauthorizedForUnauthenticatedUser() throws Exception {
        mockMvc.perform(get("/api/metrics/summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }
}
