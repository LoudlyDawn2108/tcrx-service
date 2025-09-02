package com.tcrx.domain.repository;

import com.tcrx.auth.model.User;
import com.tcrx.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.relational.core.conversion.DbActionExecutionException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Testcontainers
@Transactional
class UserRepositoryIntegrationTest {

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
    void shouldSaveAndRetrieveUser() {
        // Given
        User user = User.create("testuser", "hashedpassword");

        // When
        User saved = userRepository.save(user);
        // Fetch the entity to get database-generated values
        User retrieved = userRepository.findById(saved.id()).orElseThrow();

        // Then
        assertThat(retrieved.id()).isNotNull();
        assertThat(retrieved.username()).isEqualTo("testuser");
        assertThat(retrieved.passwordHash()).isEqualTo("hashedpassword");
        assertThat(retrieved.creditsCached()).isEqualTo(0);
        assertThat(retrieved.createdAt()).isNotNull();
    }

    @Test
    void shouldFindUserByUsername() {
        // Given
        User user = User.create("findme", "password");
        userRepository.save(user);

        // When
        Optional<User> found = userRepository.findByUsername("findme");

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().username()).isEqualTo("findme");
    }

    @Test
    void shouldEnforceUsernameUniqueness() {
        // Given
        User user1 = User.create("duplicate", "password1");
        User user2 = User.create("duplicate", "password2");
        
        userRepository.save(user1);

        // When & Then
        assertThatThrownBy(() -> userRepository.save(user2))
                .isInstanceOf(DbActionExecutionException.class);
    }
}
