package com.tcrx.infrastructure.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Custom health indicator that checks database connectivity and basic functionality.
 */
@Component
public class DatabaseHealthIndicator implements HealthIndicator {

    private final DataSource dataSource;

    public DatabaseHealthIndicator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Health health() {
        try (Connection connection = dataSource.getConnection()) {
            // Test basic connectivity
            if (!connection.isValid(5)) {
                return Health.down()
                        .withDetail("reason", "Database connection is not valid")
                        .build();
            }

            // Test a simple query to ensure tables exist
            try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM users");
                 ResultSet resultSet = statement.executeQuery()) {
                
                if (resultSet.next()) {
                    int userCount = resultSet.getInt(1);
                    return Health.up()
                            .withDetail("database", "PostgreSQL")
                            .withDetail("userCount", userCount)
                            .withDetail("status", "Connected and tables accessible")
                            .build();
                }
            }

            return Health.down()
                    .withDetail("reason", "Unable to query user table")
                    .build();

        } catch (Exception e) {
            return Health.down()
                    .withDetail("error", e.getMessage())
                    .withException(e)
                    .build();
        }
    }
}
