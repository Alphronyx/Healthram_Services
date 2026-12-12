/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Catalogue of every error the API can return.
 *
 * <p>Each constant carries a stable, client-facing {@link #code() code} and the HTTP status it maps
 * to. The human-readable message lives in {@code messages/messages.properties} under the key {@code
 * HR.<code>}, so that it can be translated without touching code.
 *
 * <p>Clients must branch on {@link #code()}, never on the message text.
 */
public enum ErrorCode {

  // ── Generic ───────────────────────────────────────────────────────────
  /** Request body or parameters failed validation. */
  VALIDATION_FAILED("HRGEN001", HttpStatus.BAD_REQUEST),
  /** Unexpected server-side failure. Details are logged, never returned. */
  INTERNAL_ERROR("HRGEN002", HttpStatus.INTERNAL_SERVER_ERROR),
  /** A unique value (such as an e-mail address) is already in use. */
  DUPLICATE_RESOURCE("HRGEN003", HttpStatus.CONFLICT),
  /** Request body is missing or not valid JSON. */
  MALFORMED_REQUEST("HRGEN004", HttpStatus.BAD_REQUEST),
  /** The requested resource does not exist. */
  RESOURCE_NOT_FOUND("HRGEN005", HttpStatus.NOT_FOUND),
  /** The caller exceeded a rate limit; see the {@code Retry-After} header. */
  RATE_LIMITED("HRGEN006", HttpStatus.TOO_MANY_REQUESTS),
  /** A downstream dependency (for example the SMS gateway) is unavailable. */
  SERVICE_UNAVAILABLE("HRGEN007", HttpStatus.SERVICE_UNAVAILABLE),

  // ── Auth ──────────────────────────────────────────────────────────────
  /** The OTP does not match. */
  INVALID_OTP("HRAUTH001", HttpStatus.UNAUTHORIZED),
  /** No active OTP exists for this request: it expired or was already used. */
  OTP_EXPIRED("HRAUTH002", HttpStatus.UNAUTHORIZED),
  /** The request has no valid access token. */
  AUTHENTICATION_REQUIRED("HRAUTH003", HttpStatus.UNAUTHORIZED),
  /** The authenticated user lacks the role required for this operation. */
  ACCESS_DENIED("HRAUTH004", HttpStatus.FORBIDDEN),
  /** The refresh token is unknown, expired, revoked or was replayed. */
  INVALID_REFRESH_TOKEN("HRAUTH005", HttpStatus.UNAUTHORIZED),
  /** E-mail/password pair is wrong (also returned for unknown or locked accounts). */
  INVALID_CREDENTIALS("HRAUTH006", HttpStatus.UNAUTHORIZED),
  /** Too many wrong OTPs; OTP sign-in is paused for this number. */
  OTP_LOCKED("HRAUTH007", HttpStatus.TOO_MANY_REQUESTS),
  /** An OTP was requested again before the resend cool-down elapsed. */
  OTP_RESEND_TOO_SOON("HRAUTH008", HttpStatus.TOO_MANY_REQUESTS),
  /** The staff MFA challenge is unknown or expired; sign in again. */
  MFA_CHALLENGE_INVALID("HRAUTH009", HttpStatus.UNAUTHORIZED),
  /** The account has been disabled by an administrator. */
  ACCOUNT_DISABLED("HRAUTH010", HttpStatus.FORBIDDEN),
  /** The new password does not meet the password policy. */
  PASSWORD_POLICY_VIOLATION("HRAUTH011", HttpStatus.BAD_REQUEST),
  /** The user account does not exist. */
  ACCOUNT_NOT_FOUND("HRAUTH012", HttpStatus.NOT_FOUND),
  /** A staff member opening a patient record must state why (header {@code X-Access-Reason}). */
  ACCESS_REASON_REQUIRED("HRAUTH013", HttpStatus.BAD_REQUEST),
  /** The code from the authenticator app does not match. */
  INVALID_MFA_CODE("HRAUTH014", HttpStatus.UNAUTHORIZED),
  /** The staff account is not active yet or is suspended; sign-in is not allowed. */
  ACCOUNT_NOT_ACTIVE("HRAUTH015", HttpStatus.FORBIDDEN),

  // ── Staff management ────────────────────────────────────────────────
  /** A workforce account with this e-mail address or mobile number already exists. */
  STAFF_ACCOUNT_EXISTS("HRSTF001", HttpStatus.CONFLICT),
  /** The role cannot be granted or revoked through this endpoint. */
  ROLE_NOT_MANAGEABLE("HRSTF002", HttpStatus.FORBIDDEN),
  /** Staff cannot change their own roles or status. */
  SELF_MANAGEMENT_FORBIDDEN("HRSTF003", HttpStatus.FORBIDDEN),
  /** The invitation link is unknown, expired or already used. */
  INVITATION_INVALID("HRSTF004", HttpStatus.BAD_REQUEST),
  /** The pharmacy is suspended or closed; its team cannot be changed. */
  PHARMACY_NOT_OPERATIONAL("HRSTF005", HttpStatus.CONFLICT),
  /** The PIN code is unknown or not served. */
  PINCODE_NOT_SERVICEABLE("HRSTF006", HttpStatus.BAD_REQUEST),
  /** A pharmacist needs council registration details. */
  PHARMACIST_REGISTRATION_REQUIRED("HRSTF007", HttpStatus.BAD_REQUEST),
  /** The account's status does not allow this change. */
  ACCOUNT_STATE_CONFLICT("HRSTF008", HttpStatus.CONFLICT);

  private final String code;
  private final HttpStatus status;

  ErrorCode(String code, HttpStatus status) {
    this.code = code;
    this.status = status;
  }

  /**
   * Returns the stable code sent to clients in the {@code errorCode} problem-detail property.
   *
   * @return the error code, for example {@code HRAUTH001}
   */
  public String code() {
    return code;
  }

  /**
   * Returns the HTTP status this error is reported with.
   *
   * @return the HTTP status
   */
  public HttpStatus status() {
    return status;
  }

  /**
   * Returns the key of this error's message in {@code messages/messages.properties}.
   *
   * @return the message key, for example {@code HR.HRAUTH001}
   */
  public String messageKey() {
    return "HR." + code;
  }
}
