/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** Where a data request stands. */
public enum DataRequestStatus implements DbValued {
  /** Waiting for the compliance team. */
  OPEN,
  /** Done. */
  COMPLETED,
  /** Refused, with the reason in the resolution. */
  REJECTED,
  /** Withdrawn by the patient's side before it was done. */
  CANCELLED
}
