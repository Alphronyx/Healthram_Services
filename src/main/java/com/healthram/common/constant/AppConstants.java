/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.constant;

/**
 * Application-level constants for HealthRam.
 *
 * <p>Use these throughout the codebase instead of magic strings/numbers.
 */
public final class AppConstants {

  private AppConstants() {}

  // ─── API versioning ───────────────────────────────────────────────────
  public static final String API_V1 = "/v1";
  public static final String SUCCESS_CODE = "HR_SUCCESS";

  // ─── OTP ──────────────────────────────────────────────────────────────
  /** Number of digits in a login OTP (BRD: OTP has 6 digits). */
  public static final int OTP_DIGITS = 6;

  /** Number of digits in a delivery OTP. */
  public static final int DELIVERY_OTP_DIGITS = 4;

  // ─── Prescription ─────────────────────────────────────────────────────
  /** Maximum supply allowed per order in days (BRD: limited to 30 days per order). */
  public static final int MAX_SUPPLY_DAYS_PER_ORDER = 30;

  /**
   * Percentage of current supply consumed before a refill is eligible (BRD: refill opens when
   * about 80% is used).
   */
  public static final int REFILL_ELIGIBILITY_PERCENT = 80;

  // ─── File upload ──────────────────────────────────────────────────────
  /** Maximum prescription file size in bytes (10 MB). */
  public static final long MAX_PRESCRIPTION_FILE_BYTES = 10L * 1024 * 1024;

  // ─── Pagination defaults ──────────────────────────────────────────────
  public static final int DEFAULT_PAGE = 0;
  public static final int DEFAULT_PAGE_SIZE = 20;
  public static final int MAX_PAGE_SIZE = 100;

  // ─── Date/time ────────────────────────────────────────────────────────
  public static final String INDIA_TIME_ZONE = "Asia/Kolkata";

  // ─── Languages ────────────────────────────────────────────────────────
  public static final String LANG_EN = "en";
  public static final String LANG_HI = "hi";
  public static final String LANG_OD = "od";

  // ─── HTTP headers ─────────────────────────────────────────────────────
  public static final String HEADER_AUTHORIZATION = "Authorization";
  public static final String HEADER_BEARER_PREFIX = "Bearer ";
  public static final String HEADER_X_PATIENT_ID = "X-Patient-Id";
  public static final String HEADER_X_REQUEST_ID = "X-Request-Id";
  public static final String HEADER_X_SESSION_ID = "X-Session-Id";
}
