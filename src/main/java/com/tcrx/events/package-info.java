/**
 * Events module for Server-Sent Events (SSE) and domain event publishing.
 * 
 * This module handles:
 * - SSE endpoint management and user isolation
 * - Job event broadcasting to connected clients
 * - Heartbeat functionality to keep connections alive
 * - Event serialization and delivery
 * - Domain events for cross-module communication
 * 
 * Key components:
 * - {@link com.tcrx.events.controller.SseController} - SSE REST endpoint
 * - {@link com.tcrx.events.service.SseEventService} - Connection management and broadcasting
 * - {@link com.tcrx.events.service.SseJobEventPublisher} - Job event publisher implementation
 * - {@link com.tcrx.events.dto.JobEvent} - Event payload types
 * 
 * Exported types:
 * - JobCreatedEvent - Published when a job is created
 * - JobAttemptEvent - Published when a job attempt is started/completed
 * - JobSucceededEvent - Published when a job succeeds
 * - JobFailedEvent - Published when a job fails permanently
 * - CreditDebitedEvent - Published when credits are debited
 * - UserRegisteredEvent - Published when a user registers
 */
package com.tcrx.events;
