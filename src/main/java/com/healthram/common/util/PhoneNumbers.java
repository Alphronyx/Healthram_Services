/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import java.util.Optional;
import java.util.regex.Pattern;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;

/**
 * Normalises and masks Indian mobile numbers.
 *
 * <p>Every mobile number is stored and compared in E.164 form ({@code +91XXXXXXXXXX}). Accepted
 * input forms are a bare 10-digit number, {@code 0} + 10 digits, {@code 91} + 10 digits and {@code
 * +91} + 10 digits; spaces, hyphens and parentheses are ignored. Indian mobile numbers start with
 * 6, 7, 8 or 9.
 *
 * <p>Mobile numbers are personal data under the DPDP Act 2023: log only the {@linkplain
 * #mask(String) masked} form.
 */
public final class PhoneNumbers {

  private static final String COUNTRY_CODE = "+91";
  private static final Pattern SEPARATORS = Pattern.compile("[\\s\\-()]");
  private static final Pattern INDIAN_MOBILE = Pattern.compile("^(?:\\+?91|0)?([6-9]\\d{9})$");

  private PhoneNumbers() {}

  /**
   * Normalises a mobile number to E.164.
   *
   * @param raw the number as entered by the user; may be {@code null}
   * @return the E.164 number, or empty if {@code raw} is not a valid Indian mobile number
   */
  public static Optional<String> normalize(String raw) {
    if (raw == null) {
      return Optional.empty();
    }
    var matcher = INDIAN_MOBILE.matcher(SEPARATORS.matcher(raw.strip()).replaceAll(""));
    return matcher.matches() ? Optional.of(COUNTRY_CODE + matcher.group(1)) : Optional.empty();
  }

  /**
   * Normalises a mobile number that has already passed request validation.
   *
   * @param raw the number as entered by the user
   * @return the E.164 number
   * @throws HealthRamException with {@code VALIDATION_FAILED} if it is not a valid mobile number
   */
  public static String require(String raw) {
    return normalize(raw)
        .orElseThrow(
            () -> new HealthRamException(ErrorCode.VALIDATION_FAILED, "invalid mobile number"));
  }

  /**
   * Reports whether a value is a valid Indian mobile number in any accepted form.
   *
   * @param raw the number as entered by the user; may be {@code null}
   * @return {@code true} if it can be normalised
   */
  public static boolean isValid(String raw) {
    return normalize(raw).isPresent();
  }

  /**
   * Masks a mobile number for logs and API responses, keeping only the last four digits.
   *
   * @param mobile a mobile number in any form; may be {@code null}
   * @return for example {@code +91******3210}, or {@code ****} if the value is too short
   */
  public static String mask(String mobile) {
    if (mobile == null || mobile.length() < 4) {
      return "****";
    }
    var lastFour = mobile.substring(mobile.length() - 4);
    var prefix = mobile.startsWith(COUNTRY_CODE) ? COUNTRY_CODE : "";
    var hidden = mobile.length() - prefix.length() - lastFour.length();
    return prefix + "*".repeat(Math.max(hidden, 0)) + lastFour;
  }
}
