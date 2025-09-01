package com.tcrx;

import com.tcrx.auth.config.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jdbc.repository.config.EnableJdbcRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJdbcRepositories
@EnableConfigurationProperties(JwtProperties.class)
@ConfigurationPropertiesScan
@EnableScheduling
public class TcrxApplication {

    public static void main(String[] args) {
        SpringApplication.run(TcrxApplication.class, args);
    }
}
