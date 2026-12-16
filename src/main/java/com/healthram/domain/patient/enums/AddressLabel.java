/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** "Save address as" on screen 1.8. */
public enum AddressLabel implements DbValued {
  /** Home. */
  HOME,
  /** Work. */
  WORK,
  /** Anything else, for example a relative's house. */
  OTHER
}
