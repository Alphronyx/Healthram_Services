/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.domain.auth.enums.CredentialKind;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.credential}: a password, PIN, TOTP seed or recovery code of an account.
 *
 * <p>Passwords and PINs are stored as one-way hashes in {@code secret_hash}. A TOTP seed must be
 * read back to check codes, so it is stored encrypted (AES-256-GCM) in {@code secret_encrypted}. An
 * account has at most one live credential of each kind except recovery codes. For a TOTP
 * credential, {@code last_used_at} holds the start of the last accepted time step, so that a code
 * cannot be used twice.
 */
@Entity
@Table(schema = "identity", name = "credential")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Credential {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, updatable = false)
  private CredentialKind kind;

  private String secretHash;

  private byte[] secretEncrypted;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  private Instant lastUsedAt;

  private Instant revokedAt;

  /**
   * Creates a hashed credential (password, PIN or recovery code).
   *
   * @param userId the account
   * @param kind the kind; not {@code TOTP}
   * @param secretHash the encoded hash
   * @return the credential
   */
  public static Credential hashed(UUID userId, CredentialKind kind, String secretHash) {
    if (kind == CredentialKind.TOTP) {
      throw new IllegalArgumentException("A TOTP seed must be stored encrypted");
    }
    var credential = new Credential();
    credential.userId = userId;
    credential.kind = kind;
    credential.secretHash = secretHash;
    return credential;
  }

  /**
   * Creates a TOTP credential.
   *
   * @param userId the account
   * @param encryptedSeed the seed, encrypted
   * @param lastUsedStepStart start of the time step of the code that confirmed the enrolment, so
   *     that the same code cannot be used again to sign in
   * @return the credential
   */
  public static Credential totp(UUID userId, byte[] encryptedSeed, Instant lastUsedStepStart) {
    var credential = new Credential();
    credential.userId = userId;
    credential.kind = CredentialKind.TOTP;
    credential.secretEncrypted = encryptedSeed.clone();
    credential.lastUsedAt = lastUsedStepStart;
    return credential;
  }

  /**
   * Returns a copy of the encrypted secret.
   *
   * @return the encrypted secret, or {@code null} for hashed credentials
   */
  public byte[] getSecretEncrypted() {
    return secretEncrypted == null ? null : secretEncrypted.clone();
  }

  /**
   * Replaces the hash, for example after a password change or a hash-strength upgrade.
   *
   * @param secretHash the new encoded hash
   */
  public void replaceHash(String secretHash) {
    this.secretHash = secretHash;
  }

  /**
   * Revokes the credential.
   *
   * @param now the current time
   */
  public void revoke(Instant now) {
    this.revokedAt = now;
  }
}
