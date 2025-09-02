package com.tcrx.recovery.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Configuration for the recovery module.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(RecoveryProperties.class)
public class RecoveryConfig {
}
