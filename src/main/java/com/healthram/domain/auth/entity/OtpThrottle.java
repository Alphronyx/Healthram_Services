/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.otp_throttle}: wrong OTP entries per mobile number, and the lock they cause. The
 * lock is on the number, not on one code, so asking for a new OTP does not reset the count.
 */
@Entity
@Table(schema = "identity", name = "otp_throttle")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OtpThrottle {

  @Id
  @Column(name = "mobile_e164")
  private String mobileE164;

  @Column(nullable = false)
  private int failedAttempts;

  @Column(nullable = false)
  private Instant windowStartedAt;

  private Instant lockedUntil;

  /**
   * Reports whether OTP entry is locked for the number.
   *
   * @param now the current time
   * @return {@code true} while the lock lasts
   */
  public boolean isLocked(Instant now) {
    return lockedUntil != null && now.isBefore(lockedUntil);
  }

  /**
   * Counts a wrong code. Failures older than {@code window} are forgotten first. On the {@code
   * maxFailures}-th failure the number is locked for {@code window} and the count restarts.
   *
   * @param maxFailures wrong codes allowed in one window
   * @param window the counting window, also the lock duration
   * @param now the current time
   * @return wrong codes left before the lock; 0 if the number is now locked
   */
  public int recordFailure(int maxFailures, Duration window, Instant now) {
    if (!now.isBefore(windowStartedAt.plus(window))) {
      failedAttempts = 0;
      windowStartedAt = now;
    }
    failedAttempts++;
    if (failedAttempts >= maxFailures) {
      failedAttempts = 0;
      windowStartedAt = now;
      lockedUntil = now.plus(window);
      return 0;
    }
    return maxFailures - failedAttempts;
  }

  /**
   * Clears the count after a correct code.
   *
   * @param now the current time
   */
  public void reset(Instant now) {
    failedAttempts = 0;
    windowStartedAt = now;
    lockedUntil = null;
  }
}
