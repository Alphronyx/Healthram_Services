/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * What a proof is bound to: a one-time challenge and the mobile number the OTP goes to. A proof
 * made for one number cannot be reused for another, and a challenge works once.
 *
 * @param challenge the challenge
 * @param mobileE164 the mobile number, E.164
 */
record AttestationBinding(String challenge, String mobileE164) {

  /**
   * Returns the text the iPhone app signs: {@code challenge + ":" + mobileE164}.
   *
   * @return the client data
   */
  String clientData() {
    return challenge + ":" + mobileE164;
  }

  /**
   * Returns the hash Android passes as {@code requestHash} and the website as Turnstile {@code
   * cData}: Base64url, without padding, of SHA-256 of the client data (43 characters).
   *
   * @return the request hash
   */
  String requestHash() {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(sha256(clientData().getBytes(StandardCharsets.UTF_8)));
  }

  /**
   * Returns SHA-256 of some bytes.
   *
   * @param data the bytes
   * @return the digest
   */
  static byte[] sha256(byte[] data) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(data);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by every Java platform", e);
    }
  }
}
