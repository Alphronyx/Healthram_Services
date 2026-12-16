/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

/**
 * What an SMS OTP proves. Mirrors the database enum {@code ref.otp_purpose}. Codes are kept apart
 * per purpose, so that a code sent for one flow can never be used in another.
 */
public enum OtpPurpose {
  /** Consumer sign-in (screens 1.2-1.4, 1.15, 6.2). */
  SIGN_IN,
  /** A family member's consent to be linked to a caregiver. */
  FAMILY_CONSENT,
  /** A guardian's consent for a minor. */
  GUARDIAN_CONSENT,
  /** Confirmation of a new device. */
  DEVICE_CHANGE,
  /**
   * The account holder confirms a sensitive change (screens 5.5 and 5.11): downloading or deleting
   * data, or closing or reopening a profile.
   */
  SENSITIVE_ACTION
}
