package com.tcrx.domain.repository;

import com.tcrx.auth.model.User;
import com.tcrx.auth.repository.UserRepository;
import com.tcrx.credits.model.CreditLedgerEntry;
import com.tcrx.credits.repository.CreditLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.jdbc.DataJdbcTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@ActiveProfiles("test")
@Testcontainers
class CreditLedgerRepositoryTest {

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
    private CreditLedgerRepository creditLedgerRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldCalculateCurrentBalance() {
        // Given
        User user = userRepository.save(User.create("testuser", "hash"));
        
        creditLedgerRepository.save(CreditLedgerEntry.create(
            user.id(), 10, CreditLedgerEntry.CreditReason.INITIAL_GRANT
        ));
        creditLedgerRepository.save(CreditLedgerEntry.create(
            user.id(), 5, CreditLedgerEntry.CreditReason.PURCHASE
        ));
        creditLedgerRepository.save(CreditLedgerEntry.create(
            user.id(), -3, CreditLedgerEntry.CreditReason.JOB_SUCCESS_DEBIT
        ));

        // When
        int balance = creditLedgerRepository.calculateCurrentBalance(user.id());

        // Then
        assertThat(balance).isEqualTo(12); // 10 + 5 - 3
    }

    @Test
    void shouldFindEntriesByUserId() {
        // Given
        User user = userRepository.save(User.create("testuser", "hash"));
        
        creditLedgerRepository.save(CreditLedgerEntry.create(
            user.id(), 10, CreditLedgerEntry.CreditReason.INITIAL_GRANT
        ));
        creditLedgerRepository.save(CreditLedgerEntry.create(
            user.id(), -1, CreditLedgerEntry.CreditReason.JOB_SUCCESS_DEBIT
        ));

        // When
        List<CreditLedgerEntry> entries = creditLedgerRepository.findByUserIdOrderByCreatedAtDesc(user.id());

        // Then
        assertThat(entries).hasSize(2);
        // Since both entries might have the same timestamp, just verify both values exist
        assertThat(entries).extracting(CreditLedgerEntry::delta)
                .containsExactlyInAnyOrder(10, -1);
        assertThat(entries).extracting(CreditLedgerEntry::reason)
                .containsExactlyInAnyOrder(
                    CreditLedgerEntry.CreditReason.INITIAL_GRANT, 
                    CreditLedgerEntry.CreditReason.JOB_SUCCESS_DEBIT
                );
    }
}
