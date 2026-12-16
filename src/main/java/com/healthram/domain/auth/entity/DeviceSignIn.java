/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.device_sign_in}: PIN, fingerprint or face sign-in on one phone.
 *
 * <p>The phone holds the private keys in its secure hardware; this row holds the public keys and an
 * Argon2id hash of the PIN. A sign-in needs a signature from the phone's key, so the PIN is useless
 * on any other phone. Too many failures revoke the row, and the phone signs in with an OTP again.
 */
@Entity
@Table(schema = "identity", name = "device_sign_in")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeviceSignIn {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, updatable = false)
  private UUID deviceId;

  @Column(nullable = false, updatable = false)
  private byte[] deviceKey;

  @Column(nullable = false, updatable = false)
  private String pinHash;

  @Column(updatable = false)
  private byte[] biometricKey;

  @Column(nullable = false)
  private int failedAttempts;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Column(nullable = false, updatable = false)
  private Instant expiresAt;

  private Instant lastUsedAt;

  private Instant revokedAt;

  private String revokedReason;

  /**
   * Sets up sign-in on a phone.
   *
   * @param userId the account
   * @param deviceId the phone
   * @param deviceKey the public key that signs PIN sign-ins (SubjectPublicKeyInfo)
   * @param pinHash the encoded PIN hash
   * @param biometricKey the public key unlocked by fingerprint or face, or {@code null}
   * @param now the current time
   * @param expiresAt when the phone must sign in with an OTP again
   * @return the new sign-in
   */
  public static DeviceSignIn create(
      UUID userId,
      UUID deviceId,
      byte[] deviceKey,
      String pinHash,
      byte[] biometricKey,
      Instant now,
      Instant expiresAt) {
    var signIn = new DeviceSignIn();
    signIn.userId = userId;
    signIn.deviceId = deviceId;
    signIn.deviceKey = deviceKey.clone();
    signIn.pinHash = pinHash;
    signIn.biometricKey = biometricKey == null ? null : biometricKey.clone();
    signIn.createdAt = now;
    signIn.expiresAt = expiresAt;
    return signIn;
  }

  /**
   * Reports whether the phone may sign in with it now.
   *
   * @param now the current time
   * @return {@code true} if not revoked or expired
   */
  public boolean isUsable(Instant now) {
    return revokedAt == null && now.isBefore(expiresAt);
  }

  /**
   * Returns a copy of the PIN key.
   *
   * @return the public key, SubjectPublicKeyInfo
   */
  public byte[] getDeviceKey() {
    return deviceKey.clone();
  }

  /**
   * Returns a copy of the fingerprint/face key.
   *
   * @return the public key, or {@code null} if fingerprint and face sign-in are off
   */
  public byte[] getBiometricKey() {
    return biometricKey == null ? null : biometricKey.clone();
  }

  /**
   * Records a successful sign-in and clears the failure count.
   *
   * @param now the current time
   */
  public void succeeded(Instant now) {
    this.failedAttempts = 0;
    this.lastUsedAt = now;
  }

  /**
   * Records a failure; at the limit, revokes the sign-in.
   *
   * @param maxFailedAttempts the limit
   * @param now the current time
   * @return attempts left; {@code 0} means it was just revoked
   */
  public int failed(int maxFailedAttempts, Instant now) {
    this.failedAttempts++;
    var left = Math.max(0, maxFailedAttempts - failedAttempts);
    if (left == 0) {
      revoke("too_many_failures", now);
    }
    return left;
  }

  /**
   * Revokes the sign-in; the phone must sign in with an OTP again.
   *
   * @param reason why, for example {@code sign_out}
   * @param now the current time
   */
  public void revoke(String reason, Instant now) {
    if (revokedAt == null) {
      this.revokedAt = now;
      this.revokedReason = reason;
    }
  }
}
