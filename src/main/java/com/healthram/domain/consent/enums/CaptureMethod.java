/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.enums;

import java.util.Locale;

/** How a consent was captured. Mirrors the check on {@code consent_ledger.capture_method}. */
public enum CaptureMethod {
  /** In the patient app, by a user signed in with an OTP. */
  APP_OTP,
  /** On the patient website, by a user signed in with an OTP. */
  WEB_OTP,
  /** On a recorded phone call with support. */
  ASSISTED_CALL,
  /** On a signed paper form. */
  PAPER;

  /**
   * Returns the value stored in the database.
   *
   * @return for example {@code app_otp}
   */
  public String dbValue() {
    return name().toLowerCase(Locale.ROOT);
  }
}
