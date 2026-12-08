/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.constant;

/**
 * Redis cache key prefixes used by HealthRam.
 *
 * <p>Format: {@code healthram:{domain}:{identifier}:{qualifier}}
 *
 * <p>Use these constants with {@link com.healthram.infrastructure.cache.OtpCacheService} and
 * {@link org.springframework.data.redis.core.RedisTemplate} to avoid key collisions.
 */
public final class CacheKeyConstants {

  private CacheKeyConstants() {}

  // ─── Auth / OTP ───────────────────────────────────────────────────────
  /** Stores the 6-digit OTP value. TTL = 5 min. */
  public static final String OTP_VALUE = "healthram:auth:otp:";

  /** Tracks wrong OTP attempt count. TTL = 15 min (lockout period). */
  public static final String OTP_ATTEMPTS = "healthram:auth:otp-attempts:";

  /** Marks an account as locked after max OTP failures. TTL = 15 min. */
  public static final String OTP_LOCK = "healthram:auth:lock:";

  /** Marks when the last OTP was sent (for resend delay enforcement). TTL = 30 s. */
  public static final String OTP_LAST_SENT = "healthram:auth:otp-last-sent:";

  // ─── Session ──────────────────────────────────────────────────────────
  /** Stores active session metadata. TTL = 7 days. */
  public static final String SESSION = "healthram:auth:session:";

  // ─── Delivery OTP ─────────────────────────────────────────────────────
  /** Stores the 4-digit delivery OTP per order. TTL = 24 h. */
  public static final String DELIVERY_OTP = "healthram:delivery:otp:";

  // ─── Medicine ─────────────────────────────────────────────────────────
  /** Cached medicine catalogue per PIN code. TTL = 6 h. */
  public static final String MEDICINE_CATALOGUE = "healthram:medicine:catalogue:";

  // ─── Patient ──────────────────────────────────────────────────────────
  /** Cached patient profile. TTL = 15 min. */
  public static final String PATIENT_PROFILE = "healthram:patient:profile:";

  // ─── Pharmacy ─────────────────────────────────────────────────────────
  /** Available pharmacies by PIN code. TTL = 1 h. */
  public static final String PHARMACY_BY_PIN = "healthram:pharmacy:by-pin:";
}
