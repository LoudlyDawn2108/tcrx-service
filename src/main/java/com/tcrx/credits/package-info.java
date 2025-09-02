/**
 * Credits module - Credit ledger and balance management.
 * <p>
 * This module manages user credit balances, debits, and grants.
 * It provides abstraction over TigerBeetle for accounting operations.
 * </p>
 * <p>
 * Exported types:
 * - CreditLedger - Credit operations interface
 * - CreditsQueryService - Credit balance queries
 * </p>
 * <p>
 * Published events:
 * - CreditDebitedEvent - When credits are debited from user account
 * </p>
 */
package com.tcrx.credits;
