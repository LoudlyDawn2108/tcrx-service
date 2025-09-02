@ApplicationModule(
    displayName = "Recovery",
    allowedDependencies = { "jobs", "infrastructure" }
)
/**
 * Recovery module - Startup recovery and maintenance operations.
 * <p>
 * Handles startup recovery of stale IN_PROGRESS jobs and scheduled purge
 * of old job attempts. This module is responsible for maintaining system
 * consistency after crashes or restarts.
 * </p>
 * <p>
 * Key responsibilities:
 * - Startup recovery: Mark stale IN_PROGRESS jobs as READY
 * - Scheduled purge: Remove old attempts beyond retention period
 * - System consistency maintenance
 * - Recovery metrics and monitoring
 * - Admin endpoints for recovery status
 * </p>
 * <p>
 * Exported types:
 * - RecoveryService - Recovery operations
 * - MaintenancePurgeLog - Purge log entries
 * </p>
 */
package com.tcrx.recovery;

import org.springframework.modulith.ApplicationModule;
