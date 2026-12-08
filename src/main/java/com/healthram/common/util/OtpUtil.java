/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import java.security.SecureRandom;

/**
 * Utility for generating cryptographically secure OTPs.
 *
 * <p>Uses {@link SecureRandom} (not {@code Math.random()}) to ensure the generated codes are
 * unpredictable. The OTP is zero-padded to exactly {@code digits} characters.
 */
public final class OtpUtil {

  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  private OtpUtil() {}

  /**
   * Generates a numeric OTP of the specified digit length.
   *
   * @param digits number of digits (e.g. 6 for login OTP, 4 for delivery OTP)
   * @return zero-padded numeric string of exactly {@code digits} length
   * @throws IllegalArgumentException if {@code digits} is less than 1
   */
  public static String generate(int digits) {
    if (digits < 1) {
      throw new IllegalArgumentException("OTP digit count must be >= 1");
    }
    int upperBound = (int) Math.pow(10, digits);
    int raw = SECURE_RANDOM.nextInt(upperBound);
    return String.format("%0" + digits + "d", raw);
  }

  /**
   * Convenience method – generates a 6-digit login OTP.
   *
   * @return 6-digit numeric string
   */
  public static String generateLoginOtp() {
    return generate(6);
  }

  /**
   * Convenience method – generates a 4-digit delivery OTP.
   *
   * @return 4-digit numeric string
   */
  public static String generateDeliveryOtp() {
    return generate(4);
  }
}
