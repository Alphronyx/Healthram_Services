/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/**
 * The answer to "Pregnant or breastfeeding?" on screen 1.10, asked only of women aged 18 and over.
 * Stored in {@code patient.pregnancy_status}.
 */
public enum PregnancyAnswer {
  /** Pregnant or breastfeeding. */
  YES,
  /** Neither. */
  NO,
  /** The question does not apply. */
  NOT_APPLICABLE,
  /** Declined to answer. */
  PREFER_NOT_TO_SAY
}
