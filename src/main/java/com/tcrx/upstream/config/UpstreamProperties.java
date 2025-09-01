package com.tcrx.upstream.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for upstream API integration.
 */
@ConfigurationProperties(prefix = "upstream")
public record UpstreamProperties(
    String baseUrl,
    String loginPath,
    String registerPathTemplate,
    int sessionTtlMinutes,
    int connectTimeoutMs,
    int readTimeoutMs
) {
}
