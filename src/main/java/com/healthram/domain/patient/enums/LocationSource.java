/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** Where the coordinates of an address came from (screen 1.8). */
public enum LocationSource implements DbValued {
  /** "Use my current location": the phone's position fix. */
  GPS,
  /** The patient moved a pin on a map to the door. */
  MAP_PIN
}
