/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Public keys from a phone's secure hardware, and the signatures they make.
 *
 * <p>Only EC P-256 (secp256r1) keys with SHA-256 ECDSA signatures are accepted: both Android
 * Keystore (including StrongBox) and the iOS Secure Enclave create them. Keys arrive Base64-encoded
 * either as X.509 SubjectPublicKeyInfo (Android {@code PublicKey.getEncoded()}) or as the 65-byte
 * uncompressed point (iOS {@code SecKeyCopyExternalRepresentation}); both are stored as
 * SubjectPublicKeyInfo. Signatures are ASN.1 DER, as both platforms produce them.
 */
public final class DeviceKeys {

  /** SubjectPublicKeyInfo header of every EC P-256 key; the 65-byte point follows. */
  private static final byte[] P256_SPKI_HEADER =
      HexFormat.of().parseHex("3059301306072a8648ce3d020106082a8648ce3d030107034200");

  private static final int UNCOMPRESSED_POINT_LENGTH = 65;
  private static final int MAX_SIGNATURE_LENGTH = 80;

  private DeviceKeys() {}

  /**
   * Reads a public key sent by the app.
   *
   * @param base64 the key, standard or URL-safe Base64
   * @return the key as SubjectPublicKeyInfo, if it is a valid EC P-256 public key
   */
  public static Optional<byte[]> parse(String base64) {
    var raw = decode(base64);
    if (raw == null) {
      return Optional.empty();
    }
    var spki = raw;
    if (raw.length == UNCOMPRESSED_POINT_LENGTH && raw[0] == 0x04) {
      spki = new byte[P256_SPKI_HEADER.length + raw.length];
      System.arraycopy(P256_SPKI_HEADER, 0, spki, 0, P256_SPKI_HEADER.length);
      System.arraycopy(raw, 0, spki, P256_SPKI_HEADER.length, raw.length);
    }
    return toKey(spki).map(PublicKey::getEncoded).filter(DeviceKeys::isP256);
  }

  /**
   * Checks a signature over a text.
   *
   * @param spki the public key, as returned by {@link #parse}
   * @param text the signed text, as UTF-8
   * @param signatureBase64 the DER signature, standard or URL-safe Base64
   * @return {@code true} only if the signature is valid
   */
  public static boolean verify(byte[] spki, String text, String signatureBase64) {
    var signature = decode(signatureBase64);
    if (signature == null || signature.length > MAX_SIGNATURE_LENGTH) {
      return false;
    }
    var key = toKey(spki);
    if (key.isEmpty()) {
      return false;
    }
    try {
      var verifier = Signature.getInstance("SHA256withECDSA");
      verifier.initVerify(key.get());
      verifier.update(text.getBytes(StandardCharsets.UTF_8));
      return verifier.verify(signature);
    } catch (GeneralSecurityException | IllegalArgumentException e) {
      return false;
    }
  }

  private static Optional<PublicKey> toKey(byte[] spki) {
    try {
      var key = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(spki));
      return key instanceof ECPublicKey ? Optional.of(key) : Optional.empty();
    } catch (GeneralSecurityException | IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  private static boolean isP256(byte[] spki) {
    return spki.length == P256_SPKI_HEADER.length + UNCOMPRESSED_POINT_LENGTH
        && Arrays.equals(
            spki, 0, P256_SPKI_HEADER.length, P256_SPKI_HEADER, 0, P256_SPKI_HEADER.length);
  }

  private static byte[] decode(String base64) {
    if (base64 == null || base64.isBlank() || base64.length() > 512) {
      return null;
    }
    var text = base64.strip();
    try {
      return text.indexOf('-') >= 0 || text.indexOf('_') >= 0
          ? Base64.getUrlDecoder().decode(text)
          : Base64.getDecoder().decode(text);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
