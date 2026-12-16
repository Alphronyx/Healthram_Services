/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code identity.app_attest_key}: an iPhone app installation's Apple-certified key. */
@Entity
@Table(schema = "identity", name = "app_attest_key")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppAttestKey {

  @Id private String keyId;

  @Column(nullable = false, updatable = false)
  private byte[] publicKey;

  @Column(nullable = false)
  private long signCount;

  @Column(nullable = false, updatable = false)
  private String environment;

  @Column(updatable = false)
  private byte[] receipt;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  private Instant lastUsedAt;

  private Instant revokedAt;

  /**
   * Records a key whose attestation was verified.
   *
   * @param keyId the key id, Base64
   * @param publicKey the public key, X.509 SubjectPublicKeyInfo
   * @param development whether it comes from a development build
   * @param receipt Apple's receipt
   * @param now the current time
   * @return the new key
   */
  public static AppAttestKey create(
      String keyId, byte[] publicKey, boolean development, byte[] receipt, Instant now) {
    var key = new AppAttestKey();
    key.keyId = keyId;
    key.publicKey = publicKey.clone();
    key.environment = development ? "development" : "production";
    key.receipt = receipt == null ? null : receipt.clone();
    key.createdAt = now;
    return key;
  }

  /**
   * Returns the public key.
   *
   * @return a copy of the X.509 SubjectPublicKeyInfo
   */
  public byte[] getPublicKey() {
    return publicKey.clone();
  }

  /**
   * Returns Apple's receipt.
   *
   * @return a copy, or {@code null}
   */
  public byte[] getReceipt() {
    return receipt == null ? null : receipt.clone();
  }

  /**
   * Reports whether the key may still be used.
   *
   * @return {@code true} unless revoked
   */
  public boolean isUsable() {
    return revokedAt == null;
  }

  /**
   * Accepts an assertion's counter, which must be higher than the last one.
   *
   * @param counter the assertion's counter
   * @param now the current time
   * @return {@code false} for a counter that is not higher: a replay or a cloned key
   */
  public boolean advance(long counter, Instant now) {
    if (counter <= signCount) {
      return false;
    }
    signCount = counter;
    lastUsedAt = now;
    return true;
  }
}
