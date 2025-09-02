/**
 * Infrastructure module for shared configurations and utilities.
 * This module provides:
 * - Time providers and scheduling utilities
 * - ID generation services
 * - Transaction management
 * - Database migration (Flyway)
 * - Cross-cutting concerns
 */
@ApplicationModule(
    displayName = "Infrastructure",
    allowedDependencies = {}
)
package com.tcrx.infrastructure;

import org.springframework.modulith.ApplicationModule;
