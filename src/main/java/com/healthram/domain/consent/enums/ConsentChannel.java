/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.enums;

/** Where a signed-in patient changed a consent; recorded as its capture method. */
public enum ConsentChannel {
  /** The patient app. */
  APP(CaptureMethod.APP_OTP),
  /** The patient website. */
  WEB(CaptureMethod.WEB_OTP);

  private final CaptureMethod captureMethod;

  ConsentChannel(CaptureMethod captureMethod) {
    this.captureMethod = captureMethod;
  }

  /**
   * Returns how a consent changed on this channel is recorded.
   *
   * @return the capture method
   */
  public CaptureMethod captureMethod() {
    return captureMethod;
  }
}
