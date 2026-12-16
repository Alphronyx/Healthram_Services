/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/**
 * The account status the patient sees in Account (screen 5.1, BR-GAP-041). Derived from the
 * enrollment status; the pharmacist's review of the profile does not hold the patient back.
 */
public enum AccountState {
  /** The profile is not finished. */
  PENDING,
  /** The patient can upload prescriptions and order. */
  ACTIVE,
  /** Ordering is paused, for example after a payment or safety issue. Records are kept. */
  SUSPENDED,
  /** The account was closed. Records the law requires are kept. */
  CLOSED
}
