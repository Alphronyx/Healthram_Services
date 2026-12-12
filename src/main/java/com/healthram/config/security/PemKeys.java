/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Pattern;

/** Parses PEM-encoded elliptic-curve keys with the JDK only (no extra crypto provider). */
final class PemKeys {

  private static final Pattern PEM_ARMOUR = Pattern.compile("-----(BEGIN|END) [A-Z ]+-----");
  private static final Pattern WHITESPACE = Pattern.compile("\\s");

  private PemKeys() {}

  /**
   * Parses a PKCS#8 ({@code BEGIN PRIVATE KEY}) EC private key.
   *
   * @param pem the PEM text; literal {@code \n} sequences are accepted, as environment variables
   *     often carry them
   * @return the private key
   * @throws IllegalStateException if the PEM is not a PKCS#8 EC private key
   */
  static ECPrivateKey parsePrivateKey(String pem) {
    try {
      var key = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(decode(pem)));
      return (ECPrivateKey) key;
    } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
      throw new IllegalStateException(
          "JWT signing private key is not a valid PKCS#8 EC key (BEGIN PRIVATE KEY)", e);
    }
  }

  /**
   * Parses an X.509 SubjectPublicKeyInfo ({@code BEGIN PUBLIC KEY}) EC public key.
   *
   * @param pem the PEM text; literal {@code \n} sequences are accepted
   * @return the public key
   * @throws IllegalStateException if the PEM is not an X.509 EC public key
   */
  static ECPublicKey parsePublicKey(String pem) {
    try {
      var key = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(decode(pem)));
      return (ECPublicKey) key;
    } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
      throw new IllegalStateException(
          "JWT public key is not a valid X.509 EC key (BEGIN PUBLIC KEY)", e);
    }
  }

  private static byte[] decode(String pem) {
    var body = PEM_ARMOUR.matcher(pem.replace("\\n", "\n")).replaceAll("");
    return Base64.getDecoder().decode(WHITESPACE.matcher(body).replaceAll(""));
  }
}
