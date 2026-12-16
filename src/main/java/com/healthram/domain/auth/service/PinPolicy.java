/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.util.Set;

/**
 * Rules for a sign-in PIN: exactly the configured number of digits, and not one of the PINs people
 * pick most (NIST SP 800-63B-4 §3.1.1.2: refuse commonly used values).
 */
public final class PinPolicy {

  /** Common PINs that the repeated/consecutive rules below do not already catch. */
  private static final Set<String> COMMON =
      Set.of(
          "1212", "1122", "1313", "2000", "1004", "2580", "0852", "1357", "2468", "6969", "1010",
          "2020", "2021", "2022", "2023", "2024", "2025", "2026", "1100", "0011", "121212",
          "112233", "123123", "147258", "159753", "258369", "102030", "101010", "000123", "696969");

  private PinPolicy() {}

  /**
   * Reports whether a PIN may be used.
   *
   * @param pin the PIN
   * @param length the required number of digits
   * @return {@code true} if acceptable
   */
  public static boolean isAcceptable(String pin, int length) {
    if (pin == null || pin.length() != length || !pin.chars().allMatch(c -> c >= '0' && c <= '9')) {
      return false;
    }
    return !allSame(pin) && !consecutive(pin, 1) && !consecutive(pin, -1) && !COMMON.contains(pin);
  }

  private static boolean allSame(String pin) {
    return pin.chars().allMatch(c -> c == pin.charAt(0));
  }

  /** {@code 1234}, {@code 4567}, {@code 3210}, {@code 9876}. */
  private static boolean consecutive(String pin, int step) {
    for (var i = 1; i < pin.length(); i++) {
      if (pin.charAt(i) - pin.charAt(i - 1) != step) {
        return false;
      }
    }
    return true;
  }
}
