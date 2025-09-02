package com.tcrx.domain.repository;

import com.tcrx.auth.model.User;
import com.tcrx.auth.repository.UserRepository;
import com.tcrx.jobs.model.RegistrationJob;
import com.tcrx.jobs.repository.RegistrationJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.jdbc.DataJdbcTest;
import org.springframework.data.relational.core.conversion.DbActionExecutionException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJdbcTest
@ActiveProfiles("test")
@Testcontainers
class RegistrationJobRepositoryTest {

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
    private RegistrationJobRepository registrationJobRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldSaveAndFindRegistrationJob() {
        // Given
        User user = userRepository.save(User.create("testuser", "hash"));
        RegistrationJob job = RegistrationJob.create(
            user.id(),
            "CS101",
            "2024F",
            Instant.now().plusSeconds(3600),
            "unique-key-123",
            100,
            30000L
        );

        // When
        RegistrationJob saved = registrationJobRepository.save(job);

        // Then
        assertThat(saved).isNotNull();
        assertThat(saved.id()).isNotNull();
        assertThat(saved.userId()).isEqualTo(user.id());
        assertThat(saved.courseSubjectId()).isEqualTo("CS101");
        assertThat(saved.idempotencyKey()).isEqualTo("unique-key-123");
    }

    @Test
    void shouldEnforceIdempotencyKeyUniqueness() {
        // Given
        User user = userRepository.save(User.create("testuser", "hash"));
        String duplicateKey = "duplicate-key";
        
        RegistrationJob job1 = RegistrationJob.create(
            user.id(), "CS101", "2024F", Instant.now().plusSeconds(3600),
            duplicateKey, 100, 30000L
        );
        
        RegistrationJob job2 = RegistrationJob.create(
            user.id(), "CS102", "2024F", Instant.now().plusSeconds(3600),
            duplicateKey, 100, 30000L
        );

        // When/Then
        registrationJobRepository.save(job1);
        
        assertThatThrownBy(() -> registrationJobRepository.save(job2))
            .isInstanceOf(DbActionExecutionException.class);
    }

    @Test
    void shouldFindJobByIdempotencyKey() {
        // Given
        User user = userRepository.save(User.create("testuser", "hash"));
        String idempotencyKey = "test-key-456";
        RegistrationJob job = RegistrationJob.create(
            user.id(), "CS101", "2024F", Instant.now().plusSeconds(3600),
            idempotencyKey, 100, 30000L
        );
        registrationJobRepository.save(job);

        // When
        RegistrationJob found = registrationJobRepository.findByIdempotencyKey(idempotencyKey).orElse(null);

        // Then
        assertThat(found).isNotNull();
        assertThat(found.idempotencyKey()).isEqualTo(idempotencyKey);
        assertThat(found.courseSubjectId()).isEqualTo("CS101");
    }
}
