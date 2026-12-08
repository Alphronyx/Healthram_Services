/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.enums;

/** Status of a prescription in the HealthRam review workflow (screens 2.5–2.8). */
public enum PrescriptionStatus {
  UPLOADED,
  UNDER_REVIEW,
  CLARIFICATION_NEEDED,
  VERIFIED,
  REJECTED
}
