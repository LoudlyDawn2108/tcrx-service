package com.tcrx.upstream.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("upstream_sessions")
public record UpstreamSession(
    @Id Long id,
    @Column("user_id") UUID userId,
    String cookie,
    @Column("expires_at") Instant expiresAt,
    @ReadOnlyProperty @Column("created_at") Instant createdAt
) {
    public static UpstreamSession create(UUID userId, String cookie, Instant expiresAt) {
        return new UpstreamSession(
            null, // Auto-generated
            userId,
            cookie,
            expiresAt,
            null // Let database handle timestamp
        );
    }
    
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
