/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.auth.enums.AuthMethod;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.session}: one signed-in device.
 *
 * <p>A session is usable while it is not revoked, its absolute expiry ({@code expires_at}) has not
 * passed and it was last used within its idle timeout. The refresh token is stored only as a
 * SHA-256 hash and changes on every refresh. {@code issued_at} is the sign-in time and never
 * changes; {@code last_seen_at} is the last refresh.
 */
@Entity
@Table(schema = "identity", name = "session")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSession {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(updatable = false)
  private UUID deviceId;

  @Column(nullable = false)
  private String refreshTokenHash;

  @Column(nullable = false, updatable = false)
  private Instant issuedAt;

  @Column(nullable = false, updatable = false)
  private Instant expiresAt;

  private Instant lastSeenAt;

  @Column(nullable = false, updatable = false)
  private int idleTimeoutMinutes;

  /** How the session was signed in ({@link AuthMethod#dbValue()}); {@code null} on older rows. */
  @Column(updatable = false)
  private String authMethod;

  private Instant revokedAt;

  private String revokedReason;

  /**
   * Starts a session.
   *
   * @param userId the account
   * @param deviceId the device, or {@code null}
   * @param refreshTokenHash SHA-256 of the first refresh token
   * @param now the sign-in time
   * @param idleTimeout the idle timeout
   * @param absoluteTimeout the absolute lifetime
   * @param authMethod how the user signed in
   * @return the session
   */
  public static UserSession start(
      UUID userId,
      UUID deviceId,
      String refreshTokenHash,
      Instant now,
      Duration idleTimeout,
      Duration absoluteTimeout,
      AuthMethod authMethod) {
    var session = new UserSession();
    session.userId = userId;
    session.deviceId = deviceId;
    session.refreshTokenHash = refreshTokenHash;
    session.issuedAt = now;
    session.lastSeenAt = now;
    session.expiresAt = now.plus(absoluteTimeout);
    session.authMethod = authMethod.dbValue();
    session.idleTimeoutMinutes = (int) Math.max(1, idleTimeout.toMinutes());
    return session;
  }

  /**
   * Reports whether the session may still be refreshed.
   *
   * @param now the current time
   * @return {@code true} if not revoked, not expired and not idle for too long
   */
  public boolean isUsable(Instant now) {
    return revokedAt == null && now.isBefore(expiresAt) && now.isBefore(idleDeadline());
  }

  /**
   * Returns when the current refresh token stops working if unused: the idle deadline, capped by
   * the absolute expiry.
   *
   * @return the refresh-token expiry
   */
  public Instant refreshTokenExpiresAt() {
    var idle = idleDeadline();
    return idle.isBefore(expiresAt) ? idle : expiresAt;
  }

  /**
   * Replaces the refresh token after a successful refresh.
   *
   * @param newHash SHA-256 of the new token
   * @param now the current time
   */
  public void rotate(String newHash, Instant now) {
    this.refreshTokenHash = newHash;
    this.lastSeenAt = now;
  }

  /**
   * Ends the session. Has no effect if it already ended.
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

  private Instant idleDeadline() {
    var lastActivity = lastSeenAt != null ? lastSeenAt : issuedAt;
    return lastActivity.plus(Duration.ofMinutes(idleTimeoutMinutes));
  }

  /**
   * Returns how the session was signed in.
   *
   * @param fallback the method for rows from before it was recorded
   * @return the method
   */
  public AuthMethod authMethodOr(AuthMethod fallback) {
    return authMethod == null ? fallback : AuthMethod.fromDb(authMethod);
  }
}
