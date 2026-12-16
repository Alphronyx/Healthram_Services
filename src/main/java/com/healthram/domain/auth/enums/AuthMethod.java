/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

import java.util.List;

/**
 * How a session was signed in. Stored in {@code identity.session.amr} and carried in access tokens
 * as the {@code amr} claim (RFC 8176 values).
 */
public enum AuthMethod {
  /** SMS one-time code (consumers). */
  OTP("otp", List.of("otp", "sms")),
  /** Password plus authenticator-app code (staff). */
  PASSWORD_TOTP("pwd+totp", List.of("pwd", "otp", "mfa")),
  /** PIN plus a key held in the phone's secure hardware (consumers). */
  PIN("pin", List.of("pin", "hwk", "mfa")),
  /** Fingerprint or face check that unlocks a key in the phone's secure hardware (consumers). */
  BIOMETRIC("biometric", List.of("user", "hwk", "mfa"));

  private final String dbValue;
  private final List<String> amr;

  AuthMethod(String dbValue, List<String> amr) {
    this.dbValue = dbValue;
    this.amr = amr;
  }

  /**
   * Returns the value stored in {@code identity.session.amr}.
   *
   * @return for example {@code pwd+totp}
   */
  public String dbValue() {
    return dbValue;
  }

  /**
   * Returns the RFC 8176 method references for the access token.
   *
   * @return for example {@code ["pwd", "otp", "mfa"]}
   */
  public List<String> amr() {
    return amr;
  }

  /**
   * Parses a stored value.
   *
   * @param dbValue the value of {@code identity.session.amr}
   * @return the method
   * @throws IllegalArgumentException if unknown
   */
  public static AuthMethod fromDb(String dbValue) {
    for (var method : values()) {
      if (method.dbValue.equals(dbValue)) {
        return method;
      }
    }
    throw new IllegalArgumentException("Unknown auth method: " + dbValue);
  }
}
