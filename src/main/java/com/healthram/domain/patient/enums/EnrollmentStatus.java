/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/**
 * Where a patient is in enrolment; every change is kept in {@code patient.status_history}. Stored
 * as {@code ref.enrollment_status}.
 */
public enum EnrollmentStatus {
  /** Sign-up started. */
  STARTED,
  /** Waiting for the required consents. */
  PENDING_CONSENT,
  /** Waiting for pharmacist review. */
  PENDING_PHARMACIST,
  /** Enrolled. */
  ACTIVE,
  /** Service paused. */
  PAUSED,
  /** Enrolment ended. */
  CLOSED;

  /**
   * Returns the status shown to the patient (screen 5.1). Once the consents are given the patient
   * may upload and order while the pharmacist's review is pending.
   *
   * @return the account state
   */
  public AccountState accountState() {
    return switch (this) {
      case STARTED, PENDING_CONSENT -> AccountState.PENDING;
      case PENDING_PHARMACIST, ACTIVE -> AccountState.ACTIVE;
      case PAUSED -> AccountState.SUSPENDED;
      case CLOSED -> AccountState.CLOSED;
    };
  }
}
