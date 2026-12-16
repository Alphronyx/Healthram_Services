/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/** Who stands behind an allergy or condition. Stored in {@code verification}. */
public enum VerificationStatus {
  /** Entered by the patient or someone acting for them; not checked yet. */
  PATIENT_REPORTED,
  /** Confirmed by a HealthRam pharmacist. The patient's side cannot remove it. */
  PHARMACIST_VERIFIED,
  /** Ruled out by a HealthRam pharmacist. */
  REFUTED
}
