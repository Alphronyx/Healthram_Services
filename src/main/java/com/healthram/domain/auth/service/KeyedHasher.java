/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import com.healthram.domain.auth.config.AuthProperties;

/**
 * Hashes low-entropy secrets and personal data with HMAC-SHA256 under a server-side key.
 *
 * <p>Used for OTPs and for mobile numbers in Redis keys. A plain hash of a 6-digit OTP or a
 * 10-digit mobile number can be reversed by trying every value; with a secret key it cannot, unless
 * the key also leaks. This applies DPDP Rule 6's "obfuscation or masking" safeguard to data held in
 * Redis.
 */
@Component
public class KeyedHasher {

  private static final String ALGORITHM = "HmacSHA256";

  private final SecretKeySpec key;

  /**
   * Creates the hasher with the key from {@code healthram.auth.otp.hash-secret}.
   *
   * @param properties the auth properties
   */
  public KeyedHasher(AuthProperties properties) {
    this.key =
        new SecretKeySpec(
            properties.otp().hashSecret().getBytes(StandardCharsets.UTF_8), ALGORITHM);
  }

  /**
   * Computes the keyed hash of a value.
   *
   * @param value the value to hash
   * @return the lowercase hex HMAC-SHA256
   */
  public String hash(String value) {
    try {
      var mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HmacSHA256 is required by every Java platform", e);
    }
  }
}
