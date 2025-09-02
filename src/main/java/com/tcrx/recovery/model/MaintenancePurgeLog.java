package com.tcrx.recovery.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

@Table("maintenance_purge_log")
public record MaintenancePurgeLog(
    @Id Integer id,
    String entity,
    int count,
    @ReadOnlyProperty @Column("ran_at") Instant ranAt
) {
    public static MaintenancePurgeLog create(String entity, int count) {
        return new MaintenancePurgeLog(
            null, // Auto-generated
            entity,
            count,
            null // Let database handle timestamp
        );
    }
}
