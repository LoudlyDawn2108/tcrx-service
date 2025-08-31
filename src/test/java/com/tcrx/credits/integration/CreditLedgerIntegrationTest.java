package com.tcrx.credits.integration;

import com.tcrx.credits.service.CreditLedger;
import com.tcrx.domain.model.User;
import com.tcrx.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
@Transactional
class CreditLedgerIntegrationTest {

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
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("credits.engine", () -> "jdbc");
    }

    @Autowired
    private CreditLedger creditLedger;

    @Autowired
    private UserRepository userRepository;

    private UUID userId;

    @BeforeEach
    void setUp() {
        // Create unique user for each test to avoid conflicts
        String uniqueUsername = "testuser_" + System.currentTimeMillis() + "_" + Math.random();
        User user = User.create(uniqueUsername, "passwordhash").withCredits(0);
        User savedUser = userRepository.save(user);
        userId = savedUser.getId();
    }

    @Test
    void grantAndDebit_shouldWorkCorrectly() {
        // Grant credits
        creditLedger.grant(userId, 100L, "MANUAL_GRANT");
        
        // Check balance
        assertThat(creditLedger.balance(userId)).isEqualTo(100L);
        
        // Debit some credits (no job ID)
        boolean result = creditLedger.debitIfSufficient(userId, 40L, "JOB_SUCCESS_DEBIT", null);
        assertThat(result).isTrue();
        assertThat(creditLedger.balance(userId)).isEqualTo(60L);
        
        // Try to debit more than available
        result = creditLedger.debitIfSufficient(userId, 100L, "JOB_SUCCESS_DEBIT", null);
        assertThat(result).isFalse();
        assertThat(creditLedger.balance(userId)).isEqualTo(60L);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED) // Don't run in transaction for concurrency test
    void concurrentDebit_shouldBeAtomic() throws InterruptedException {
        // Setup: Grant 100 credits
        creditLedger.grant(userId, 100L, "MANUAL_GRANT");
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        
        ExecutorService executor = Executors.newFixedThreadPool(10);
        
        // Try to debit 20 credits concurrently 10 times (total 200, but only 100 available)
        for (int i = 0; i < 10; i++) {
            CompletableFuture.runAsync(() -> {
                boolean result = creditLedger.debitIfSufficient(userId, 20L, "JOB_SUCCESS_DEBIT", null);
                if (result) {
                    successCount.incrementAndGet();
                } else {
                    failureCount.incrementAndGet();
                }
            }, executor);
        }
        
        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);
        
        // Should have exactly 5 successes (100 / 20) and 5 failures
        assertThat(successCount.get()).isEqualTo(5);
        assertThat(failureCount.get()).isEqualTo(5);
        assertThat(creditLedger.balance(userId)).isEqualTo(0L);
    }

    @Test
    void multipleGrants_shouldAccumulate() {
        // Grant credits multiple times
        creditLedger.grant(userId, 50L, "MANUAL_GRANT");
        creditLedger.grant(userId, 30L, "MANUAL_GRANT");
        creditLedger.grant(userId, 20L, "MANUAL_GRANT");
        
        // Should have total of 100 credits
        assertThat(creditLedger.balance(userId)).isEqualTo(100L);
    }
}
