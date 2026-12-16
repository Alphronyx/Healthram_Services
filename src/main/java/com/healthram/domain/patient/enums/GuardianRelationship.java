/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** How a guardian is related to a minor. Mirrors the check on {@code patient.guardian}. */
public enum GuardianRelationship implements DbValued {
  /** Mother. */
  MOTHER,
  /** Father. */
  FATHER,
  /** A legal guardian appointed by a court. */
  LEGAL_GUARDIAN,
  /** Another guardian. */
  OTHER
}
