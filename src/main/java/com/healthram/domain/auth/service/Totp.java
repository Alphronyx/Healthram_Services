/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.OptionalLong;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Time-based one-time passwords (RFC 6238) as used by Google Authenticator, Microsoft Authenticator
 * and similar apps: HMAC-SHA1, 30-second steps, 6 digits.
 *
 * <p>A code is accepted for the current step and one step either side, to allow for clock drift on
 * the phone. Each step can be used only once: the caller passes the last step it accepted, and
 * older or equal steps are refused (RFC 6238 §5.2).
 */
public final class Totp {

  /** Length of a TOTP step. */
  public static final long STEP_SECONDS = 30;

  private static final int DIGITS = 6;
  private static final int SECRET_BYTES = 20;
  private static final int DRIFT_STEPS = 1;
  private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  private static final SecureRandom RANDOM = new SecureRandom();

  private Totp() {}

  /**
   * Generates a new random 160-bit seed, the size RFC 4226 recommends for HMAC-SHA1.
   *
   * @return the seed
   */
  public static byte[] newSecret() {
    var secret = new byte[SECRET_BYTES];
    RANDOM.nextBytes(secret);
    return secret;
  }

  /**
   * Checks a code.
   *
   * @param secret the seed
   * @param code the code the user typed
   * @param now the current time
   * @param lastUsedStep the last step already accepted for this seed, or {@code -1}
   * @return the matching step, or empty if the code is wrong, too old or already used
   */
  public static OptionalLong verify(byte[] secret, String code, Instant now, long lastUsedStep) {
    if (code == null || code.length() != DIGITS || !code.chars().allMatch(Character::isDigit)) {
      return OptionalLong.empty();
    }
    var current = stepAt(now);
    var expected = code.getBytes(StandardCharsets.US_ASCII);
    var match = OptionalLong.empty();
    // Check every candidate step, so the time taken does not reveal which one matched.
    for (long step = current - DRIFT_STEPS; step <= current + DRIFT_STEPS; step++) {
      var candidate = generate(secret, step).getBytes(StandardCharsets.US_ASCII);
      if (MessageDigest.isEqual(candidate, expected) && step > lastUsedStep && match.isEmpty()) {
        match = OptionalLong.of(step);
      }
    }
    return match;
  }

  /**
   * Computes the code for a step. Exposed for tests and for the local development launcher.
   *
   * @param secret the seed
   * @param step the step number
   * @return the 6-digit code
   */
  public static String generate(byte[] secret, long step) {
    try {
      var mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(secret, "HmacSHA1"));
      var hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
      var offset = hash[hash.length - 1] & 0x0f;
      var binary =
          ((hash[offset] & 0x7f) << 24)
              | ((hash[offset + 1] & 0xff) << 16)
              | ((hash[offset + 2] & 0xff) << 8)
              | (hash[offset + 3] & 0xff);
      return String.format("%06d", binary % 1_000_000);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HmacSHA1 is required by every Java platform", e);
    }
  }

  /**
   * Returns the step number of an instant.
   *
   * @param instant the time
   * @return the step number
   */
  public static long stepAt(Instant instant) {
    return Math.floorDiv(instant.getEpochSecond(), STEP_SECONDS);
  }

  /**
   * Returns the start time of a step.
   *
   * @param step the step number
   * @return the instant the step starts
   */
  public static Instant stepStart(long step) {
    return Instant.ofEpochSecond(step * STEP_SECONDS);
  }

  /**
   * Encodes a seed in Base32 (RFC 4648, no padding), the form people type into authenticator apps.
   *
   * @param secret the seed
   * @return for example {@code JBSWY3DPEHPK3PXP}
   */
  public static String toBase32(byte[] secret) {
    var out = new StringBuilder();
    int buffer = 0;
    int bits = 0;
    for (byte b : secret) {
      buffer = (buffer << 8) | (b & 0xff);
      bits += 8;
      while (bits >= 5) {
        out.append(BASE32.charAt((buffer >> (bits - 5)) & 0x1f));
        bits -= 5;
      }
    }
    if (bits > 0) {
      out.append(BASE32.charAt((buffer << (5 - bits)) & 0x1f));
    }
    return out.toString();
  }

  /**
   * Decodes a Base32 seed; spaces and lower case are allowed.
   *
   * @param base32 the encoded seed
   * @return the seed
   * @throws IllegalArgumentException if the text is not Base32
   */
  public static byte[] fromBase32(String base32) {
    var clean = base32.replace(" ", "").replace("=", "").toUpperCase(Locale.ROOT);
    var out = ByteBuffer.allocate(clean.length() * 5 / 8);
    int buffer = 0;
    int bits = 0;
    for (char c : clean.toCharArray()) {
      int value = BASE32.indexOf(c);
      if (value < 0) {
        throw new IllegalArgumentException("Not Base32: " + c);
      }
      buffer = (buffer << 5) | value;
      bits += 5;
      if (bits >= 8) {
        out.put((byte) (buffer >> (bits - 8)));
        bits -= 8;
      }
    }
    return out.array();
  }

  /**
   * Builds the {@code otpauth://} URI that authenticator apps read from a QR code.
   *
   * @param issuer the service name, for example {@code HealthRam}
   * @param accountName the label for the account, for example the e-mail address
   * @param secret the seed
   * @return the URI
   */
  public static String otpauthUri(String issuer, String accountName, byte[] secret) {
    var label = encode(issuer) + ":" + encode(accountName);
    return "otpauth://totp/"
        + label
        + "?secret="
        + toBase32(secret)
        + "&issuer="
        + encode(issuer)
        + "&algorithm=SHA1&digits="
        + DIGITS
        + "&period="
        + STEP_SECONDS;
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
