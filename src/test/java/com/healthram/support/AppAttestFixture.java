/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.DERTaggedObject;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import com.fasterxml.jackson.dataformat.cbor.databind.CBORMapper;

/**
 * Builds Apple App Attest attestations and assertions as an iPhone would, signed by a test
 * certificate authority in place of Apple's. Configure the verifier with {@link #rootPem()}.
 */
public final class AppAttestFixture {

  /** The App ID the fixture attests to. */
  public static final String TEAM_ID = "TEAM123456";

  /** The bundle id the fixture attests to. */
  public static final String BUNDLE_ID = "in.healthram.app";

  private static final String NONCE_EXTENSION = "1.2.840.113635.100.8.2";
  private static final byte[] AAGUID_PRODUCTION =
      Arrays.copyOf("appattest".getBytes(StandardCharsets.US_ASCII), 16);
  private static final byte[] AAGUID_DEVELOPMENT =
      "appattestdevelop".getBytes(StandardCharsets.US_ASCII);
  private static final AtomicLong SERIAL = new AtomicLong(1);

  private final CBORMapper cbor = new CBORMapper();
  private final KeyPair rootKeys = ecKeys();
  private final X509Certificate root;
  private final KeyPair intermediateKeys = ecKeys();
  private final X509Certificate intermediate;

  /** Creates a new test certificate authority. */
  public AppAttestFixture() {
    var name = new X500Name("CN=Test App Attestation Root CA");
    root = certificate(name, rootKeys.getPublic(), name, rootKeys.getPrivate(), true, null);
    intermediate =
        certificate(
            new X500Name("CN=Test App Attestation CA 1"),
            intermediateKeys.getPublic(),
            name,
            rootKeys.getPrivate(),
            true,
            null);
  }

  /**
   * Returns the root certificate, PEM.
   *
   * @return the PEM text
   */
  public String rootPem() {
    var out = new StringWriter();
    try (var writer = new JcaPEMWriter(out)) {
      writer.writeObject(root);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out.toString();
  }

  /** A Secure Enclave key, with what the app sends when it registers it. */
  public final class Key {
    private final KeyPair keys = ecKeys();
    private final byte[] keyId = sha256(uncompressed((ECPublicKey) keys.getPublic()));
    private long counter;

    private Key() {}

    /**
     * Returns the key id, Base64, as {@code DCAppAttestService.generateKey} gives it.
     *
     * @return the key id
     */
    public String keyId() {
      return Base64.getEncoder().encodeToString(keyId);
    }

    /**
     * Returns an attestation of this key, Base64.
     *
     * @param challenge the server challenge whose SHA-256 is the client data hash
     * @param options what to change from a valid attestation
     * @return the attestation object
     */
    public String attestation(String challenge, Options options) {
      var authData =
          concat(
              sha256(options.appId().getBytes(StandardCharsets.UTF_8)),
              new byte[] {0x41},
              ByteBuffer.allocate(4).putInt(options.counter()).array(),
              options.development() ? AAGUID_DEVELOPMENT : AAGUID_PRODUCTION,
              new byte[] {0, 32},
              keyId);
      var nonce =
          sha256(concat(authData, sha256(options.nonceChallenge(challenge).getBytes(UTF8))));
      var issuer = options.otherAuthority() ? new AppAttestFixture() : AppAttestFixture.this;
      var credential =
          certificate(
              new X500Name("CN=" + java.util.HexFormat.of().formatHex(keyId)),
              keys.getPublic(),
              new X500Name("CN=Test App Attestation CA 1"),
              issuer.intermediateKeys.getPrivate(),
              false,
              nonce);
      var statement = new LinkedHashMap<String, Object>();
      statement.put("x5c", List.of(encoded(credential), encoded(issuer.intermediate)));
      statement.put("receipt", "test-receipt".getBytes(StandardCharsets.US_ASCII));
      var object = new LinkedHashMap<String, Object>();
      object.put("fmt", "apple-appattest");
      object.put("attStmt", statement);
      object.put("authData", authData);
      return Base64.getEncoder().encodeToString(write(object));
    }

    /**
     * Returns an assertion over some client data, Base64, with the next counter value.
     *
     * @param clientData the text the app signs ({@code challenge + ":" + mobileE164})
     * @return the assertion object
     */
    public String assertion(String clientData) {
      return assertion(clientData, ++counter);
    }

    /**
     * Returns an assertion over some client data with a given counter, Base64.
     *
     * @param clientData the text the app signs
     * @param counterValue the signature counter
     * @return the assertion object
     */
    public String assertion(String clientData, long counterValue) {
      var authData =
          concat(
              sha256((TEAM_ID + "." + BUNDLE_ID).getBytes(StandardCharsets.UTF_8)),
              new byte[] {0x01},
              ByteBuffer.allocate(4).putInt((int) counterValue).array());
      var nonce = sha256(concat(authData, sha256(clientData.getBytes(UTF8))));
      try {
        var signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(keys.getPrivate());
        signer.update(nonce);
        var object = new LinkedHashMap<String, Object>();
        object.put("signature", signer.sign());
        object.put("authenticatorData", authData);
        return Base64.getEncoder().encodeToString(write(object));
      } catch (GeneralSecurityException e) {
        throw new IllegalStateException(e);
      }
    }
  }

  /**
   * Makes a new key.
   *
   * @return the key
   */
  public Key newKey() {
    return new Key();
  }

  /**
   * What to change from a valid attestation.
   *
   * @param appId the App ID the key is bound to
   * @param counter the counter, 0 in a valid attestation
   * @param development whether the key comes from a development build
   * @param otherAuthority whether the certificates come from a different authority
   * @param wrongChallenge whether the nonce covers a different challenge
   */
  public record Options(
      String appId,
      int counter,
      boolean development,
      boolean otherAuthority,
      boolean wrongChallenge) {

    /** A valid production attestation. */
    public static final Options VALID =
        new Options(TEAM_ID + "." + BUNDLE_ID, 0, false, false, false);

    String nonceChallenge(String challenge) {
      return wrongChallenge ? challenge + "-other" : challenge;
    }
  }

  private static final java.nio.charset.Charset UTF8 = StandardCharsets.UTF_8;

  private byte[] write(Map<String, Object> object) {
    try {
      return cbor.writeValueAsBytes(object);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static X509Certificate certificate(
      X500Name subject,
      PublicKey publicKey,
      X500Name issuer,
      PrivateKey issuerKey,
      boolean authority,
      byte[] nonce) {
    var now = Instant.now();
    try {
      var builder =
          new JcaX509v3CertificateBuilder(
              issuer,
              BigInteger.valueOf(SERIAL.getAndIncrement()),
              Date.from(now.minus(Duration.ofDays(1))),
              Date.from(now.plus(Duration.ofDays(365))),
              subject,
              publicKey);
      if (authority) {
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(true));
        builder.addExtension(
            Extension.keyUsage, true, new KeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
      }
      if (nonce != null) {
        builder.addExtension(
            new ASN1ObjectIdentifier(NONCE_EXTENSION),
            false,
            new DERSequence(new DERTaggedObject(true, 1, new DEROctetString(nonce))));
      }
      var signer = new JcaContentSignerBuilder("SHA256withECDSA").build(issuerKey);
      return new JcaX509CertificateConverter().getCertificate(builder.build(signer));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] encoded(X509Certificate certificate) {
    try {
      return certificate.getEncoded();
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static KeyPair ecKeys() {
    try {
      var generator = KeyPairGenerator.getInstance("EC");
      generator.initialize(new ECGenParameterSpec("secp256r1"));
      return generator.generateKeyPair();
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] uncompressed(ECPublicKey key) {
    var point = ByteBuffer.allocate(65);
    point.put((byte) 0x04);
    point.put(fixed32(key.getW().getAffineX().toByteArray()));
    point.put(fixed32(key.getW().getAffineY().toByteArray()));
    return point.array();
  }

  private static byte[] fixed32(byte[] value) {
    var out = new byte[32];
    var length = Math.min(value.length, 32);
    System.arraycopy(value, value.length - length, out, 32 - length, length);
    return out;
  }

  private static byte[] sha256(byte[] data) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(data);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] concat(byte[]... parts) {
    var length = Arrays.stream(parts).mapToInt(p -> p.length).sum();
    var out = ByteBuffer.allocate(length);
    for (var part : parts) {
      out.put(part);
    }
    return out.array();
  }
}
