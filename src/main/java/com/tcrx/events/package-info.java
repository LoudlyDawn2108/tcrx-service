@ApplicationModule(
    allowedDependencies = {}
)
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
 * - {@link com.tcrx.events.service.EventPublisherImpl} - Event publisher implementation
 * - {@link com.tcrx.events.dto.JobEvent} - Event payload types
 * 
 * Exported types:
 * - EventPublisher - API for publishing domain events
 * - JobStatusUpdateEvent - Published for SSE streaming
 * - UserActivityEvent - Published for observability
 * - JobSucceededEvent - Published when a job succeeds
 */
package com.tcrx.events;

import org.springframework.modulith.ApplicationModule;
