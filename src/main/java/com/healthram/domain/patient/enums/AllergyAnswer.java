/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/** The answer to "Any allergies?" on screen 1.10. Stored in {@code patient.allergy_declaration}. */
public enum AllergyAnswer {
  /** Has allergies, listed with the answer. */
  YES,
  /** Has no known allergies. */
  NO,
  /** Does not know. */
  UNSURE
}
