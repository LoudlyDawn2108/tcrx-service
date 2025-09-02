package com.tcrx.recovery.controller;

import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.recovery.service.RecoveryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "recovery.adminEndpointEnabled=true"
})
class RecoveryAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecoveryService recoveryService;

    @Test
    @WithMockUser(roles = "ADMIN")
    void previewRecovery_WithAdminRole_ReturnsPreview() throws Exception {
        // Given
        RegistrationJob staleJob = createStaleJob();
        when(recoveryService.getStaleJobs()).thenReturn(List.of(staleJob));
        when(recoveryService.previewPurgeCount()).thenReturn(25L);

        // When & Then
        mockMvc.perform(get("/api/admin/recovery/preview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staleJobCount").value(1))
                .andExpect(jsonPath("$.purgeableAttempts").value(25))
                .andExpect(jsonPath("$.staleJobs").isArray())
                .andExpect(jsonPath("$.staleJobs[0].id").value(staleJob.id().toString()));
    }

    @Test
    @WithMockUser(roles = "USER")
    void previewRecovery_WithUserRole_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/recovery/preview"))
                .andExpect(status().isForbidden());
    }

    @Test
    void previewRecovery_WithoutAuth_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/recovery/preview"))
                .andExpect(status().isForbidden());
    }

    private RegistrationJob createStaleJob() {
        Instant now = Instant.now();
        return new RegistrationJob(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "CS101",
            "2025-1",
            now.plusSeconds(3600),
            JobStatus.IN_PROGRESS,
            "stale-key",
            100,
            30000L,
            now.minusSeconds(7200),
            now.minusSeconds(3600),
            null,
            now.minusSeconds(3600),
            false
        );
    }
}
