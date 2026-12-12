/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

/**
 * Lifecycle of an account. Mirrors the database enum {@code ref.account_status}.
 *
 * <p>A temporary lock after wrong passwords is separate ({@code locked_until}); the status does not
 * change for it.
 */
public enum AccountStatus {
  /** Created but not usable yet: a staff account becomes active once its TOTP is set up. */
  PENDING,
  /** The account can sign in. */
  ACTIVE,
  /** Locked by an administrator or the security team, for example after suspected misuse. */
  LOCKED,
  /** Disabled by an administrator; it cannot sign in and all its sessions are revoked. */
  DISABLED
}
