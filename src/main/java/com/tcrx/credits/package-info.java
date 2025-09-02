/**
 * Credits module - Credit ledger and balance management.
 * <p>
 * This module manages user credit balances, debits, and grants.
 * It provides abstraction over TigerBeetle for accounting operations.
 * </p>
 * <p>
 * Exported types (public API):
 * - com.tcrx.credits.api.CreditService - Credit operations interface
 * - com.tcrx.credits.api.InsufficientCreditsException - Public exception for insufficient credits
 * </p>
 * <p>
 * Published events:
 * - CreditDebitedEvent - When credits are debited from user account
 * </p>
 */
@ org.springframework.modulith.ApplicationModule(
    displayName = "Credits",
    allowedDependencies = { "auth", "infrastructure" }
)

package com.tcrx.credits;
