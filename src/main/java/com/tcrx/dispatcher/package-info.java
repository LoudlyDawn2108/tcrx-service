/**
 * Dispatcher module - Job execution and retry engine.
 * <p>
 * This module executes READY jobs, manages retry logic, and handles state transitions.
 * It coordinates with the upstream module for actual registration attempts.
 * </p>
 * <p>
 * Exported types:
 * - DispatcherService - Job execution operations
 * </p>
 * <p>
 * Published events:
 * - JobStatusUpdateEvent - When job status changes
 * - JobSucceededEvent - When a job succeeds
 * </p>
 */
@ApplicationModule(
    allowedDependencies = {"scheduler", "upstream", "events", "jobs", "credits", "infrastructure"}
)

package com.tcrx.dispatcher;

import org.springframework.modulith.ApplicationModule;
