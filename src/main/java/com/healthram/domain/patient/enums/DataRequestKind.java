/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** What a patient asked for on screen 5.5, "Privacy and my data". */
public enum DataRequestKind implements DbValued {
  /** "Download my data": a copy of what we hold, by e-mail. Needs an OTP. */
  DOWNLOAD,
  /** "Correct my data": the patient describes what is wrong. */
  CORRECTION,
  /** "Request deletion": everything except records the law requires us to keep. Needs an OTP. */
  DELETION;

  /**
   * Whether the patient must confirm with an OTP first.
   *
   * @return {@code true} for a download or deletion
   */
  public boolean needsOtp() {
    return this != CORRECTION;
  }
}
