/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** What happened on one call. */
public enum CallOutcome implements DbValued {
  /** Spoke to the patient or the person who signed up: closes the call-back. */
  REACHED,
  /** No answer, busy or switched off: the call-back stays open, up to the limit. */
  NO_ANSWER,
  /** The number does not belong to them: closes the call-back. */
  WRONG_NUMBER,
  /** They did not want to be called: closes the call-back. */
  DECLINED;

  /**
   * Reports whether this outcome closes the call-back.
   *
   * @return {@code true} unless nobody answered
   */
  public boolean closes() {
    return this != NO_ANSWER;
  }
}
