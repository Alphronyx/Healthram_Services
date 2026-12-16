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
  /** The PIN is wrong, or the phone's signature does not match. */
  DEVICE_SIGN_IN_FAILED("HRAUTH016", HttpStatus.UNAUTHORIZED),
  /**
   * PIN or fingerprint sign-in is not available on this phone: never set up, expired, turned off,
   * or locked after too many wrong PINs. The app signs in with an OTP instead.
   */
  DEVICE_SIGN_IN_UNAVAILABLE("HRAUTH017", HttpStatus.UNAUTHORIZED),
  /** The PIN is too easy to guess (repeated or consecutive digits) or has the wrong length. */
  WEAK_PIN("HRAUTH018", HttpStatus.BAD_REQUEST),
  /** The action needs a fresh OTP sign-in on this phone. */
  RECENT_SIGN_IN_REQUIRED("HRAUTH019", HttpStatus.FORBIDDEN),
  /** The sign-in challenge is unknown, expired or already used; ask for a new one. */
  DEVICE_CHALLENGE_INVALID("HRAUTH020", HttpStatus.UNAUTHORIZED),
  /** The request did not prove it comes from the genuine app or a person (anti SMS-pumping). */
  APP_NOT_VERIFIED("HRAUTH021", HttpStatus.FORBIDDEN),
  /** The account has its own profile: its name is changed on that profile (screen 5.1). */
  ACCOUNT_NAME_FROM_PROFILE("HRAUTH022", HttpStatus.CONFLICT),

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
  ACCOUNT_STATE_CONFLICT("HRSTF008", HttpStatus.CONFLICT),

  // ── Patient profile ─────────────────────────────────────────────────
  /** The account already has its own patient profile; it can only be edited. */
  PROFILE_ALREADY_EXISTS("HRPAT001", HttpStatus.CONFLICT),
  /** The person is under 18: a parent or guardian must add them and consent. */
  GUARDIAN_REQUIRED("HRPAT002", HttpStatus.BAD_REQUEST),
  /** Guardian details were sent for a person who is 18 or older. */
  GUARDIAN_NOT_ALLOWED("HRPAT003", HttpStatus.BAD_REQUEST),
  /** An adult family member needs their own mobile number, to consent by OTP. */
  PATIENT_MOBILE_REQUIRED("HRPAT004", HttpStatus.BAD_REQUEST),
  /** The PIN code is not in our list, so the state must be entered. */
  ADDRESS_STATE_REQUIRED("HRPAT005", HttpStatus.BAD_REQUEST),
  /** The call-back is already closed; open calls only can be recorded. */
  SUPPORT_CALLBACK_CLOSED("HRPAT006", HttpStatus.CONFLICT),
  /** The default address cannot be removed; another one must be made the default first (5.3). */
  DEFAULT_ADDRESS_REMOVAL("HRPAT007", HttpStatus.CONFLICT),
  /** The patient already has the most saved addresses allowed (5.3). */
  ADDRESS_LIMIT_REACHED("HRPAT008", HttpStatus.CONFLICT),
  /** The chosen channel needs a consent that is not given, for example WhatsApp (5.4). */
  NOTIFICATION_CONSENT_MISSING("HRPAT009", HttpStatus.CONFLICT),
  /** A request of this kind is already open for the patient (5.5). */
  DATA_REQUEST_ALREADY_OPEN("HRPAT010", HttpStatus.CONFLICT),
  /**
   * The account status does not allow this change, for example reopening an open account (5.11).
   */
  PATIENT_STATUS_CONFLICT("HRPAT011", HttpStatus.CONFLICT),
  /** The data request is already closed (5.5). */
  DATA_REQUEST_CLOSED("HRPAT012", HttpStatus.CONFLICT),
  /** Withdrawing this access would leave nobody able to manage the patient's profile (5.5). */
  LAST_MANAGER_LINK("HRPAT013", HttpStatus.CONFLICT),
  /** A copy of the data is sent by e-mail, so the profile needs an e-mail address first (5.5). */
  DATA_DOWNLOAD_EMAIL_REQUIRED("HRPAT014", HttpStatus.CONFLICT),

  // ── Consent ─────────────────────────────────────────────────────────
  /** A required consent, or the Terms of Use and Privacy Policy, was not accepted. */
  CONSENT_REQUIRED("HRCNS001", HttpStatus.BAD_REQUEST),
  /** The Terms of Use or Privacy Policy shown is not the latest version; show it again. */
  LEGAL_DOCUMENT_OUTDATED("HRCNS002", HttpStatus.CONFLICT),
  /** The wording of a consent shown is not the latest version, or unknown; show it again. */
  CONSENT_TEXT_OUTDATED("HRCNS003", HttpStatus.CONFLICT),
  /**
   * A required consent cannot be withdrawn on its own: the service cannot run without it, so the
   * patient closes the account instead.
   */
  REQUIRED_CONSENT_LOCKED("HRCNS004", HttpStatus.CONFLICT),
  /** This version of a legal text is already published in this language; publish a new version. */
  LEGAL_DOCUMENT_VERSION_EXISTS("HRCNS005", HttpStatus.CONFLICT),
  /** A new version of a legal text must be later than the current one. */
  LEGAL_DOCUMENT_VERSION_NOT_NEWER("HRCNS006", HttpStatus.CONFLICT),
  /** A translation must be of the current English version, published in English first. */
  LEGAL_DOCUMENT_NOT_CURRENT_VERSION("HRCNS007", HttpStatus.CONFLICT);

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
