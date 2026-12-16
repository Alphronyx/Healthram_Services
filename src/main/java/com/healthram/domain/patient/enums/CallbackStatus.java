/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** Whether support still has to call. */
public enum CallbackStatus implements DbValued {
  /** To be called. */
  OPEN,
  /** Done, with an outcome. */
  CLOSED
}
