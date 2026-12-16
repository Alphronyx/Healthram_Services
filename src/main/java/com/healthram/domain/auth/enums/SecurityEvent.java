/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

/**
 * Security-relevant events (DPDP Rule 6 logging and monitoring; HIPAA §164.312(b) audit controls).
 *
 * <p>Every event is written to the {@code SECURITY_AUDIT} log. Events with a {@linkplain
 * #loginEvent() login-event name} are also stored in the append-only {@code identity.login_event}
 * table, for investigations.
 */
public enum SecurityEvent {
  /** An OTP SMS was sent. */
  OTP_SENT("otp_sent", false),
  /** A wrong OTP was entered. */
  OTP_FAILED("otp_failed", true),
  /** Too many wrong OTPs; OTP sign-in is paused for the mobile number. */
  OTP_LOCKED("otp_locked", true),
  /** A consumer account was created on first sign-in. */
  ACCOUNT_REGISTERED(null, false),
  /** Sign-in completed and a session started. */
  LOGIN_SUCCEEDED("sign_in", false),
  /** Staff password check failed (also for unknown, disabled and locked accounts). */
  LOGIN_FAILED("password_failed", true),
  /** A staff account was locked for a while after repeated wrong passwords. */
  ACCOUNT_LOCKED(null, true),
  /** Staff password accepted; the authenticator code is now required. */
  MFA_CHALLENGE_ISSUED(null, false),
  /** A wrong authenticator code was entered. */
  MFA_FAILED("mfa_failed", true),
  /** A staff member set up their authenticator app. */
  MFA_ENROLLED(null, false),
  /** An administrator reset a staff member's authenticator. */
  MFA_RESET(null, true),
  /** An access token was renewed with a refresh token. */
  TOKEN_REFRESHED(null, false),
  /** A refresh token was used twice: probable theft; the session was revoked. */
  REFRESH_TOKEN_REUSED("session_revoked", true),
  /** The user signed out of one session. */
  LOGOUT("sign_out", false),
  /** One session was ended by its user from another device, or by an administrator. */
  SESSION_REVOKED("session_revoked", false),
  /** All sessions of a user were revoked. */
  ALL_SESSIONS_REVOKED("session_revoked", false),
  /** A staff password was changed. */
  PASSWORD_CHANGED(null, false),
  /** A staff account was created. */
  ACCOUNT_CREATED(null, false),
  /** An account was disabled. */
  ACCOUNT_DISABLED(null, true),
  /** An account was re-enabled. */
  ACCOUNT_ENABLED(null, false),
  /** A role was granted. */
  ROLE_GRANTED(null, false),
  /** A role was revoked. */
  ROLE_REVOKED(null, false),
  /** A staff invitation link was sent. */
  INVITATION_SENT(null, false),
  /** A staff member used their invitation link and set a password. */
  INVITATION_ACCEPTED(null, false),
  /** An invitation link was used that is unknown, expired or already used. */
  INVITATION_REJECTED(null, true),
  /** An administrator reset a staff member's password and authenticator. */
  ACCESS_RESET(null, true),
  /** PIN or fingerprint sign-in was turned on for a phone. */
  DEVICE_SIGN_IN_ENABLED(null, false),
  /** PIN or fingerprint sign-in was turned off for a phone. */
  DEVICE_SIGN_IN_DISABLED(null, false),
  /** A wrong PIN, or a signature that does not match the phone's key. */
  DEVICE_SIGN_IN_FAILED("device_sign_in_failed", true),
  /** Too many wrong PINs: PIN sign-in on the phone was turned off; an OTP is needed. */
  DEVICE_SIGN_IN_LOCKED("device_sign_in_locked", true),
  /** A request to send an OTP came without a valid proof that it is from the genuine app. */
  ATTESTATION_FAILED(null, true),
  /** An iPhone registered an App Attest key. */
  APP_ATTEST_KEY_REGISTERED(null, false),
  /** A rate limit was exceeded. */
  RATE_LIMITED(null, true);

  private final String loginEvent;
  private final boolean warning;

  SecurityEvent(String loginEvent, boolean warning) {
    this.loginEvent = loginEvent;
    this.warning = warning;
  }

  /**
   * Returns the name stored in {@code identity.login_event.event}.
   *
   * @return the name, or {@code null} if the event is only logged
   */
  public String loginEvent() {
    return loginEvent;
  }

  /**
   * Reports whether the event is logged at WARN level, as a possible attack or misuse.
   *
   * @return {@code true} for warnings
   */
  public boolean isWarning() {
    return warning;
  }
}
