package com.tcrx.scheduler.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class AdvisoryLockServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("tcrx_test")
            .withUsername("test_user")
            .withPassword("test_password");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired
    private AdvisoryLockService lockService;

    @Test
    void shouldAcquireAndReleaseSchedulerLock() {
        // Initially should not hold the lock
        assertThat(lockService.isSchedulerLockHeld()).isFalse();
        
        // Should be able to acquire lock
        boolean acquired = lockService.tryAcquireSchedulerLock();
        assertThat(acquired).isTrue();
        
        // Should now hold the lock
        assertThat(lockService.isSchedulerLockHeld()).isTrue();
        
        // Should be able to release lock
        boolean released = lockService.releaseSchedulerLock();
        assertThat(released).isTrue();
        
        // Should no longer hold the lock
        assertThat(lockService.isSchedulerLockHeld()).isFalse();
    }
    
    @Test
    void shouldReacquireLockAfterRelease() {
        // Acquire lock
        assertThat(lockService.tryAcquireSchedulerLock()).isTrue();
        
        // Release lock
        assertThat(lockService.releaseSchedulerLock()).isTrue();
        
        // Should be able to acquire again
        assertThat(lockService.tryAcquireSchedulerLock()).isTrue();
        
        // Cleanup
        lockService.releaseSchedulerLock();
    }
    
    @Test
    void shouldHandleMultipleAcquireAttempts() {
        // First acquire should succeed
        assertThat(lockService.tryAcquireSchedulerLock()).isTrue();
        
        // Second acquire should also succeed (PostgreSQL advisory locks are reentrant)
        assertThat(lockService.tryAcquireSchedulerLock()).isTrue();
        
        // Should still hold the lock
        assertThat(lockService.isSchedulerLockHeld()).isTrue();
        
        // Release once
        assertThat(lockService.releaseSchedulerLock()).isTrue();
        
        // Should still hold the lock (due to reentrancy)
        assertThat(lockService.isSchedulerLockHeld()).isTrue();
        
        // Release again
        assertThat(lockService.releaseSchedulerLock()).isTrue();
        
        // Now should not hold the lock
        assertThat(lockService.isSchedulerLockHeld()).isFalse();
    }
    
    @Test
    void shouldHandleReleaseWhenNotHeld() {
        // Should not hold lock initially
        assertThat(lockService.isSchedulerLockHeld()).isFalse();
        
        // Attempting to release when not held should return false
        boolean released = lockService.releaseSchedulerLock();
        assertThat(released).isFalse();
    }
}
