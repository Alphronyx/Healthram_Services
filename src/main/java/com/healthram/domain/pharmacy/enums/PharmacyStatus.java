/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.enums;

/** Onboarding and trading status of a partner pharmacy. Stored as {@code ref.pharmacy_status}. */
public enum PharmacyStatus {
  /** Application received. */
  APPLIED,
  /** Documents being checked by HealthRam. */
  UNDER_REVIEW,
  /** Approved, not yet trading. */
  APPROVED,
  /** Live: may receive orders. */
  ACTIVE,
  /** Temporarily stopped by HealthRam. */
  SUSPENDED,
  /** No longer a partner. */
  CLOSED
}
