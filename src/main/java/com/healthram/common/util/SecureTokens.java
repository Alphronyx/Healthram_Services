/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Cryptographic helpers for secrets that HealthRam generates itself: refresh tokens, challenge ids
 * and OTP codes.
 *
 * <p>All randomness comes from a shared {@link SecureRandom}, which is thread-safe.
 */
public final class SecureTokens {

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

  private SecureTokens() {}

  /**
   * Generates a random URL-safe token.
   *
   * @param bytes number of random bytes; 32 bytes gives 256 bits of entropy
   * @return the token, Base64url-encoded without padding
   */
  public static String randomToken(int bytes) {
    var buffer = new byte[bytes];
    RANDOM.nextBytes(buffer);
    return BASE64_URL.encodeToString(buffer);
  }

  /**
   * Generates a random numeric code, such as an OTP, with uniform distribution and leading zeros.
   *
   * @param digits number of digits, between 4 and 9
   * @return the code
   * @throws IllegalArgumentException if {@code digits} is out of range
   */
  public static String randomDigits(int digits) {
    if (digits < 4 || digits > 9) {
      throw new IllegalArgumentException("digits must be between 4 and 9: " + digits);
    }
    var bound = (int) Math.pow(10, digits);
    return String.format("%0" + digits + "d", RANDOM.nextInt(bound));
  }

  /**
   * Hashes a high-entropy secret (such as a refresh token) for storage.
   *
   * <p>Use only for values with at least 128 bits of entropy. Low-entropy values such as OTPs must
   * be hashed with a keyed HMAC instead, or they can be brute-forced from the hash.
   *
   * @param value the secret
   * @return the lowercase hex SHA-256 digest
   */
  public static String sha256Hex(String value) {
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by every Java platform", e);
    }
  }

  /**
   * Compares two strings in time that does not depend on where they differ, to prevent timing
   * attacks on secrets.
   *
   * @param expected the expected value; may be {@code null}
   * @param actual the supplied value; may be {@code null}
   * @return {@code true} if both are non-null and equal
   */
  public static boolean constantTimeEquals(String expected, String actual) {
    if (expected == null || actual == null) {
      return false;
    }
    return MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
  }
}
