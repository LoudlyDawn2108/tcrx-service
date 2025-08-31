package com.tcrx.domain.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class DatabaseConnectionTest {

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
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldConnectToPostgreSQL() {
        // Verify connection works
        Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        assertThat(result).isEqualTo(1);
    }

    @Test
    void shouldHaveTablesCreated() {
        // Check if tables exist
        Integer userTableCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'users'", 
            Integer.class
        );
        assertThat(userTableCount).isEqualTo(1);
    }

    @Test
    void shouldInsertUserWithJdbcTemplate() {
        // Test direct insert with JDBC template
        UUID userId = UUID.randomUUID();
        int rowsAffected = jdbcTemplate.update(
            "INSERT INTO users (id, username, password_hash, credits_cached) VALUES (?, ?, ?, ?)",
            userId, "testuser", "hashedpass", 0
        );
        assertThat(rowsAffected).isEqualTo(1);

        // Query it back
        String username = jdbcTemplate.queryForObject(
            "SELECT username FROM users WHERE id = ?", 
            String.class, userId
        );
        assertThat(username).isEqualTo("testuser");
    }
}
