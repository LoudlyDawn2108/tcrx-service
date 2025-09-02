@ApplicationModule(
    displayName = "Upstream",
    allowedDependencies = { "auth", "infrastructure" }
)
/**
 * Upstream module - Session management and HTTP communication with university API.
 * <p>
 * This module handles session management and HTTP communication
 * with the external university registration API.
 * It manages authentication sessions and provides registration client services.
 * </p>
 * <p>
 * Exported types:
 * - UpstreamRegistrationService - Registration execution service
 * - UpstreamSession - Session domain model
 * </p>
 */
package com.tcrx.upstream;

import org.springframework.modulith.ApplicationModule;
