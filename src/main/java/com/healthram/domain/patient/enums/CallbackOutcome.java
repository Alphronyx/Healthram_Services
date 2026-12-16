/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** How a call-back ended. */
public enum CallbackOutcome implements DbValued {
  /** Spoke to them. */
  REACHED,
  /** The number does not belong to them. */
  WRONG_NUMBER,
  /** They did not want to be called. */
  DECLINED,
  /** Nobody answered the allowed number of calls. */
  UNREACHABLE;

  /**
   * Returns the outcome a closing call gives.
   *
   * @param call the call's outcome; {@link CallOutcome#NO_ANSWER} only for the last allowed call
   * @return the call-back's outcome
   */
  public static CallbackOutcome of(CallOutcome call) {
    return switch (call) {
      case REACHED -> REACHED;
      case WRONG_NUMBER -> WRONG_NUMBER;
      case DECLINED -> DECLINED;
      case NO_ANSWER -> UNREACHABLE;
    };
  }
}
