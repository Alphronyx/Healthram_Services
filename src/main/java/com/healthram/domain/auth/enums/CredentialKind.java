/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

/** Kinds of stored credential. Mirrors the database enum {@code ref.credential_kind}. */
public enum CredentialKind {
  /** A consumer's PIN: Argon2id hash. */
  PIN,
  /** A staff password: Argon2id hash. */
  PASSWORD,
  /** A staff member's TOTP seed: AES-256-GCM encrypted. */
  TOTP,
  /** A single-use staff recovery code: Argon2id hash. */
  RECOVERY_CODE
}
