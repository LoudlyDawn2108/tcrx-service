package com.tcrx.upstream.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

/**
 * Configuration for upstream module.
 */
@Configuration
@EnableConfigurationProperties(UpstreamProperties.class)
public class UpstreamConfig {
    
    @Bean
    public WebClient upstreamWebClient(UpstreamProperties properties) {
        return WebClient.builder()
            .baseUrl(properties.baseUrl())
            .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(1024 * 1024)) // 1MB
            .build();
    }
}
