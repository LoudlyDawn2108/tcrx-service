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
 * - JobAttemptEvent - When job attempts are started/completed
 * - JobSucceededEvent - When a job succeeds
 * - JobFailedEvent - When a job fails permanently
 * </p>
 */
package com.tcrx.dispatcher;
