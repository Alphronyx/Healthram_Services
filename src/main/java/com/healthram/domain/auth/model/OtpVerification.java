/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.time.Duration;
import java.util.UUID;

/** Outcome of checking an SMS OTP. Sealed, so every outcome is handled. */
public sealed interface OtpVerification {

  /**
   * The code was right. The challenge is now used up and stays as evidence.
   *
   * @param challengeId the {@code identity.otp_challenge} row that proved possession of the phone
   */
  record Verified(UUID challengeId) implements OtpVerification {}

  /**
   * The code was wrong.
   *
   * @param attemptsLeft wrong codes allowed before sign-in pauses
   */
  record WrongCode(int attemptsLeft) implements OtpVerification {}

  /**
   * The mobile number is locked after too many wrong codes.
   *
   * @param remaining how long the lock lasts
   */
  record Locked(Duration remaining) implements OtpVerification {}

  /** No code is waiting: none was sent, it expired, or it was already used. */
  record NoActiveCode() implements OtpVerification {}
}
