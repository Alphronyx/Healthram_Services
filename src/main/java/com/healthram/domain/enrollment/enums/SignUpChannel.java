/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.enums;

import com.healthram.domain.consent.enums.CaptureMethod;

/** Where the patient signed up; recorded with every consent. */
public enum SignUpChannel {
  /** The patient app. */
  APP(CaptureMethod.APP_OTP),
  /** The patient website. */
  WEB(CaptureMethod.WEB_OTP);

  private final CaptureMethod captureMethod;

  SignUpChannel(CaptureMethod captureMethod) {
    this.captureMethod = captureMethod;
  }

  /**
   * Returns how consents given on this channel are recorded.
   *
   * @return the capture method
   */
  public CaptureMethod captureMethod() {
    return captureMethod;
  }
}
