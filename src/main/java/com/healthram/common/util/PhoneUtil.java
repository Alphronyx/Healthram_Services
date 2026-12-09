/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import java.util.regex.Pattern;

/**
 * Utilities for Indian mobile number validation and normalisation.
 *
 * <p>HealthRam is India-only in MVP1; all mobile numbers are expected to be 10-digit Indian numbers
 * (optionally prefixed with {@code +91} or {@code 91}).
 */
public final class PhoneUtil {

  private static final Pattern INDIAN_MOBILE_PATTERN =
      Pattern.compile("^(?:\\+91|91)?[6-9]\\d{9}$");

  private PhoneUtil() {}

  /**
   * Returns {@code true} if the number is a valid 10-digit Indian mobile number (optionally with
   * country code).
   */
  public static boolean isValidIndianMobile(String number) {
    if (number == null || number.isBlank()) {
      return false;
    }
    return INDIAN_MOBILE_PATTERN.matcher(number.trim()).matches();
  }

  /**
   * Normalises an Indian mobile number to its bare 10-digit form (strips {@code +91} or {@code 91}
   * prefix).
   *
   * @return 10-digit number string
   * @throws IllegalArgumentException if the number is not a valid Indian mobile
   */
  public static String normalise(String number) {
    if (!isValidIndianMobile(number)) {
      throw new IllegalArgumentException("Invalid Indian mobile number: " + number);
    }
    var trimmed = number.trim();
    if (trimmed.startsWith("+91")) {
      return trimmed.substring(3);
    }
    if (trimmed.startsWith("91") && trimmed.length() == 12) {
      return trimmed.substring(2);
    }
    return trimmed;
  }

  /**
   * Masks the mobile number for safe logging – shows only last 4 digits.
   *
   * <p>Example: {@code "9876543210"} → {@code "******3210"}
   */
  public static String mask(String mobileNumber) {
    if (mobileNumber == null || mobileNumber.length() < 4) {
      return "****";
    }
    return "*".repeat(mobileNumber.length() - 4)
        + mobileNumber.substring(mobileNumber.length() - 4);
  }
}
