/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.auth.enums.OtpPurpose;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.otp_challenge}: one OTP sent by SMS. The code itself is never stored, only {@code
 * HMAC-SHA256(code, server key)}: a plain hash of six digits could be reversed at once.
 */
@Entity
@Table(schema = "identity", name = "otp_challenge")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OtpChallenge {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private OtpPurpose purpose;

  @Column(name = "mobile_e164", nullable = false, updatable = false)
  private String mobileE164;

  @Column(updatable = false)
  private UUID userId;

  @Column(nullable = false, updatable = false)
  private String otpHmac;

  @Column(nullable = false)
  private int attempts;

  @Column(nullable = false, updatable = false)
  private int maxAttempts;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Column(nullable = false, updatable = false)
  private Instant resendAllowedAt;

  @Column(nullable = false, updatable = false)
  private Instant expiresAt;

  private Instant verifiedAt;

  /** Client IP address ({@code inet}). */
  @Column(updatable = false)
  private String clientIp;

  @Column(updatable = false)
  private String deviceFingerprint;

  /**
   * Creates a challenge for a code being sent.
   *
   * @param purpose what the code is for
   * @param mobileE164 the number it is sent to
   * @param userId the account, if known
   * @param otpHmac the keyed hash of the code
   * @param maxAttempts entries allowed
   * @param now the send time
   * @param resendAllowedAt when another code may be sent
   * @param expiresAt when the code expires
   * @param clientIp the requesting IP address
   * @return the challenge
   */
  public static OtpChallenge issue(
      OtpPurpose purpose,
      String mobileE164,
      UUID userId,
      String otpHmac,
      int maxAttempts,
      Instant now,
      Instant resendAllowedAt,
      Instant expiresAt,
      String clientIp) {
    var challenge = new OtpChallenge();
    challenge.purpose = purpose;
    challenge.mobileE164 = mobileE164;
    challenge.userId = userId;
    challenge.otpHmac = otpHmac;
    challenge.maxAttempts = maxAttempts;
    challenge.createdAt = now;
    challenge.resendAllowedAt = resendAllowedAt;
    challenge.expiresAt = expiresAt;
    challenge.clientIp = clientIp;
    return challenge;
  }

  /**
   * Reports whether the code can still be entered.
   *
   * @param now the current time
   * @return {@code true} if unused, unexpired and not out of attempts
   */
  public boolean isActive(Instant now) {
    return verifiedAt == null && now.isBefore(expiresAt) && attempts < maxAttempts;
  }

  /** Counts a wrong entry. */
  public void recordWrongCode() {
    attempts = Math.min(attempts + 1, maxAttempts);
  }

  /**
   * Marks the code used.
   *
   * @param now the verification time
   */
  public void markVerified(Instant now) {
    attempts = Math.min(attempts + 1, maxAttempts);
    verifiedAt = now;
  }
}
