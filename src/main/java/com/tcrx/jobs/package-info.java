@ApplicationModule(
    displayName = "Jobs",
    allowedDependencies = {}
)
/**
 * Jobs module - Registration job aggregate and lifecycle management.
 * <p>
 * This module manages registration job creation, state tracking, and queries.
 * It handles job idempotency and provides job status information.
 * </p>
 * <p>
 * Exported types:
 * - JobService - Job creation and query operations
 * - RegistrationJob, RegistrationJobAttempt - Job domain models
 * - JobStatus - Job status enumeration
 * </p>
 * <p>
 * Published events:
 * - JobCreatedEvent - When a new job is created
 * </p>
 */
package com.tcrx.jobs;

import org.springframework.modulith.ApplicationModule;
