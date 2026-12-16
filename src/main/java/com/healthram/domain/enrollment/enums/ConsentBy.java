/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.enums;

import com.healthram.domain.auth.enums.OtpPurpose;

/** Who agrees, by OTP, when a family member is added (screen 1.16). */
public enum ConsentBy {
  /** The family member, aged 18 or over, on their own phone. */
  PATIENT(OtpPurpose.FAMILY_CONSENT),
  /** The parent or guardian of a family member under 18, on the guardian's phone. */
  GUARDIAN(OtpPurpose.GUARDIAN_CONSENT);

  private final OtpPurpose otpPurpose;

  ConsentBy(OtpPurpose otpPurpose) {
    this.otpPurpose = otpPurpose;
  }

  /**
   * Returns the purpose the OTP is issued and verified for; codes never cross purposes.
   *
   * @return the OTP purpose
   */
  public OtpPurpose otpPurpose() {
    return otpPurpose;
  }

  /**
   * Returns who must agree for a person of this age.
   *
   * @param minor whether the person is under 18
   * @return the guardian for a minor, otherwise the person
   */
  public static ConsentBy forMinor(boolean minor) {
    return minor ? GUARDIAN : PATIENT;
  }
}
