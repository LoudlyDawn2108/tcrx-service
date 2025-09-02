/**
 * Scheduler module - Job scheduling and timing management.
 * <p>
 * This module handles promotion of PENDING jobs to READY status based on start time.
 * It manages exact-second dispatch timing with configurable tolerances.
 * </p>
 * <p>
 * Exported types:
 * - SchedulerService - Job scheduling operations
 * </p>
 */
package com.tcrx.scheduler;
