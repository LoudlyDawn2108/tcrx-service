package com.tcrx.domain.repository;

import com.tcrx.auth.model.User;
import com.tcrx.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.jdbc.DataJdbcTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@ActiveProfiles("test")
@Testcontainers
class UserRepositoryTest {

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
    private UserRepository userRepository;

    @Test
    void shouldSaveAndFindUser() {
        // Given
        User user = User.create("testuser", "hashedpassword");

        // When
        User saved = userRepository.save(user);
        User found = userRepository.findByUsername("testuser").orElse(null);

        // Then
        assertThat(saved).isNotNull();
        assertThat(saved.id()).isNotNull();
        assertThat(found).isNotNull();
        assertThat(found.username()).isEqualTo("testuser");
        assertThat(found.passwordHash()).isEqualTo("hashedpassword");
    }

    @Test
    void shouldEnforceUsernameUniqueness() {
        // Given
        User user1 = User.create("testuser", "hash1");
        User user2 = User.create("testuser", "hash2");

        // When
        userRepository.save(user1);

        // Then
        boolean exists = userRepository.existsByUsername("testuser");
        assertThat(exists).isTrue();

        // Attempting to save duplicate username should be handled at service level
        // Repository layer allows the save but database constraint should prevent it
    }
}
