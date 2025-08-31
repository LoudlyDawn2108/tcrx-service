package com.tcrx.domain.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("users")
public record User(
    @Id UUID id,
    String username,
    @Column("password_hash") String passwordHash,
    @ReadOnlyProperty @Column("created_at") Instant createdAt,
    @Column("credits_cached") int creditsCached
) implements Persistable<UUID> {
    
    @Override
    public UUID getId() {
        return id;
    }
    
    @Override
    public boolean isNew() {
        return createdAt == null;
    }
    
    public static User create(String username, String passwordHash) {
        return new User(
            UUID.randomUUID(),
            username,
            passwordHash,
            null, // Will be set by database
            0
        );
    }
    
    public User withCredits(int newCredits) {
        return new User(id, username, passwordHash, createdAt, newCredits);
    }
}