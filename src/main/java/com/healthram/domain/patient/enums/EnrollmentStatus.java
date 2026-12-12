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
  CLOSED
}
