/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.time.Instant;

/**
 * The password was accepted; the authenticator code is needed next.
 *
 * @param challengeId send this with the code to {@code /v1/auth/staff/login/verify}
 * @param step {@code TOTP}: enter the code from the authenticator app; {@code TOTP_ENROLMENT}:
 *     first sign-in, add the account to an authenticator app first (scan {@code
 *     enrolment.otpauthUri} as a QR code, or type {@code enrolment.secret})
 * @param expiresAt when the challenge expires; sign in again after that
 * @param enrolment for {@code TOTP_ENROLMENT} only: the new authenticator secret
 */
public record MfaChallengeResponse(
    String challengeId, Step step, Instant expiresAt, Enrolment enrolment) {

  /** What the staff member does next. */
  public enum Step {
    /** Enter the code from the authenticator app. */
    TOTP,
    /** Set up the authenticator app, then enter its code. */
    TOTP_ENROLMENT
  }

  /**
   * A new authenticator secret, shown once.
   *
   * @param secret the secret in Base32, for typing into the app
   * @param otpauthUri the {@code otpauth://} URI, for the QR code
   */
  public record Enrolment(String secret, String otpauthUri) {

    /** Returns a description without the secret, so it cannot leak into logs. */
    @Override
    public String toString() {
      return "Enrolment[****]";
    }
  }

  /** Returns a description without the challenge id, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "MfaChallengeResponse[step=" + step + ", expiresAt=" + expiresAt + "]";
  }
}
