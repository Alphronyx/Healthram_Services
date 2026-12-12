/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import com.healthram.domain.auth.config.AuthProperties;

/**
 * Encrypts secrets that must be read back, such as TOTP seeds, with AES-256-GCM.
 *
 * <p>Format: one version byte ({@code 1}), a random 12-byte nonce, then the ciphertext with its
 * 16-byte authentication tag. The version byte allows a later move to a new key or a KMS without
 * re-encrypting everything at once. The key comes from configuration (a secret manager in
 * production) and never touches the database, so a database leak alone does not expose seeds.
 */
@Component
public class SecretCipher {

  private static final byte VERSION = 1;
  private static final int NONCE_BYTES = 12;
  private static final int TAG_BITS = 128;
  private static final String TRANSFORMATION = "AES/GCM/NoPadding";

  private final SecureRandom random = new SecureRandom();
  private final SecretKeySpec key;

  /**
   * Creates the cipher with the key from {@code healthram.auth.totp.encryption-key}.
   *
   * @param properties the auth properties
   */
  public SecretCipher(AuthProperties properties) {
    this.key =
        new SecretKeySpec(Base64.getDecoder().decode(properties.totp().encryptionKey()), "AES");
  }

  /**
   * Encrypts a secret.
   *
   * @param plaintext the secret
   * @return the versioned ciphertext
   */
  public byte[] encrypt(byte[] plaintext) {
    try {
      var nonce = new byte[NONCE_BYTES];
      random.nextBytes(nonce);
      var cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
      var ciphertext = cipher.doFinal(plaintext);
      return ByteBuffer.allocate(1 + NONCE_BYTES + ciphertext.length)
          .put(VERSION)
          .put(nonce)
          .put(ciphertext)
          .array();
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("AES-GCM encryption failed", e);
    }
  }

  /**
   * Decrypts a secret.
   *
   * @param stored the versioned ciphertext
   * @return the secret
   * @throws IllegalStateException if the data is not ours, was altered, or uses another key
   */
  public byte[] decrypt(byte[] stored) {
    if (stored == null || stored.length < 1 + NONCE_BYTES + TAG_BITS / 8 || stored[0] != VERSION) {
      throw new IllegalStateException("Unsupported encrypted secret format");
    }
    try {
      var cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, stored, 1, NONCE_BYTES));
      return cipher.doFinal(stored, 1 + NONCE_BYTES, stored.length - 1 - NONCE_BYTES);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Encrypted secret cannot be decrypted with this key", e);
    }
  }
}
