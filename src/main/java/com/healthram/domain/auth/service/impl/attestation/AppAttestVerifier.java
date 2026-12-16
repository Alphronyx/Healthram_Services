/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.cert.CertPathValidator;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.Set;

import org.bouncycastle.asn1.ASN1OctetString;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.ASN1Sequence;
import org.bouncycastle.asn1.ASN1TaggedObject;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.cbor.databind.CBORMapper;
import com.healthram.domain.auth.config.AttestationProperties;
import com.healthram.domain.auth.dto.request.AttestationRequest;
import com.healthram.domain.auth.entity.AppAttestKey;
import com.healthram.domain.auth.enums.DevicePlatform;
import com.healthram.domain.auth.repository.AppAttestKeyRepository;

/**
 * Apple App Attest, following Apple's "Validating apps that connect to your server".
 *
 * <ol>
 *   <li>Once per installation the app makes a Secure Enclave key and has Apple attest it, with
 *       {@code SHA-256(challenge)} as the client data hash. The server checks the certificate chain
 *       up to Apple's root, the nonce, the key id, the App ID, the counter and the environment,
 *       then stores the public key ({@link #attest}).
 *   <li>For each "send OTP" the app signs {@code challenge + ":" + mobileE164} with the key. The
 *       server checks the signature, the App ID and that the counter went up ({@link #verify}).
 * </ol>
 */
@Component
class AppAttestVerifier implements PlatformVerifier {

  /** SHA-256 of the Apple App Attestation Root CA shipped in {@code attestation/}. */
  static final String APPLE_ROOT_SHA256 =
      "1cb9823ba28ba6ad2d33a006941de2ae4f513ef1d4e831b9f7e0fa7b6242c932";

  private static final String APPLE_ROOT = "attestation/apple-app-attestation-root-ca.pem";
  private static final String NONCE_EXTENSION = "1.2.840.113635.100.8.2";
  private static final byte[] AAGUID_PRODUCTION =
      Arrays.copyOf("appattest".getBytes(StandardCharsets.US_ASCII), 16);
  private static final byte[] AAGUID_DEVELOPMENT =
      "appattestdevelop".getBytes(StandardCharsets.US_ASCII);

  private final AttestationProperties.Apple settings;
  private final X509Certificate root;
  private final CBORMapper cbor = new CBORMapper();
  private final AppAttestKeyRepository keys;
  private final TransactionTemplate transactions;
  private final Clock clock;

  AppAttestVerifier(
      AttestationProperties properties,
      AppAttestKeyRepository keys,
      TransactionTemplate transactions,
      Clock clock) {
    this.settings = properties.apple();
    this.root = loadRoot(settings.rootCertificate());
    this.keys = keys;
    this.transactions = transactions;
    this.clock = clock;
  }

  @Override
  public DevicePlatform platform() {
    return DevicePlatform.IOS;
  }

  @Override
  public boolean isConfigured() {
    return settings.isConfigured();
  }

  /** A key whose attestation is valid, ready to be stored. */
  record AttestedKey(String keyId, byte[] publicKey, boolean development, byte[] receipt) {}

  /** An attestation that is not valid; the message is a short reason without personal data. */
  static final class InvalidAttestation extends Exception {
    InvalidAttestation(String reason) {
      super(reason, null, false, false);
    }
  }

  /**
   * Checks a key attestation.
   *
   * @param keyId the key id, Base64
   * @param attestation the attestation object, Base64
   * @param challenge the challenge whose SHA-256 the app passed to {@code attestKey}
   * @return the key to store
   * @throws InvalidAttestation if it is not a valid attestation of this key for this app
   */
  AttestedKey attest(String keyId, String attestation, String challenge) throws InvalidAttestation {
    var keyIdBytes = decode(keyId, "keyid_encoding");
    if (keyIdBytes.length != 32) {
      throw new InvalidAttestation("keyid_length");
    }
    JsonNode object;
    try {
      object = cbor.readTree(decode(attestation, "attestation_encoding"));
    } catch (IOException e) {
      throw new InvalidAttestation("attestation_cbor");
    }
    if (!"apple-appattest".equals(object.path("fmt").asText())) {
      throw new InvalidAttestation("attestation_format");
    }
    var authData = binary(object.path("authData"), "attestation_authdata");
    var statement = object.path("attStmt");
    var chain = certificates(statement.path("x5c"));
    validateChain(chain);
    var credential = chain.getFirst();

    // The nonce in Apple's certificate covers the authenticator data and this challenge.
    var clientDataHash = AttestationBinding.sha256(challenge.getBytes(StandardCharsets.UTF_8));
    var nonce = AttestationBinding.sha256(concat(authData, clientDataHash));
    if (!MessageDigest.isEqual(nonce, certificateNonce(credential))) {
      throw new InvalidAttestation("attestation_nonce");
    }
    if (!(credential.getPublicKey() instanceof ECPublicKey publicKey)) {
      throw new InvalidAttestation("attestation_key_type");
    }
    if (!MessageDigest.isEqual(keyIdBytes, AttestationBinding.sha256(uncompressed(publicKey)))) {
      throw new InvalidAttestation("attestation_keyid");
    }

    var data = AuthenticatorData.parse(authData);
    checkAppId(data);
    if (data.counter() != 0) {
      throw new InvalidAttestation("attestation_counter");
    }
    boolean development;
    if (Arrays.equals(data.aaguid(), AAGUID_PRODUCTION)) {
      development = false;
    } else if (Arrays.equals(data.aaguid(), AAGUID_DEVELOPMENT) && settings.allowDevelopment()) {
      development = true;
    } else {
      throw new InvalidAttestation("attestation_environment");
    }
    if (!MessageDigest.isEqual(keyIdBytes, data.credentialId())) {
      throw new InvalidAttestation("attestation_credential");
    }
    var receipt =
        statement.path("receipt").isBinary() ? binary(statement.path("receipt"), "receipt") : null;
    return new AttestedKey(
        Base64.getEncoder().encodeToString(keyIdBytes),
        publicKey.getEncoded(),
        development,
        receipt);
  }

  @Override
  public AttestationVerdict verify(
      AttestationRequest request, AttestationBinding binding, String clientIp) {
    if (request.keyId() == null) {
      return AttestationVerdict.failed("apple_no_keyid");
    }
    String keyId;
    JsonNode assertion;
    try {
      keyId = Base64.getEncoder().encodeToString(decode(request.keyId(), "keyid_encoding"));
      assertion = cbor.readTree(decode(request.token(), "assertion_encoding"));
    } catch (InvalidAttestation | IOException e) {
      return AttestationVerdict.failed("apple_assertion_encoding");
    }
    return transactions.execute(tx -> verifyAssertion(keyId, assertion, binding));
  }

  private AttestationVerdict verifyAssertion(
      String keyId, JsonNode assertion, AttestationBinding binding) {
    var key = keys.findForUpdate(keyId).filter(AppAttestKey::isUsable).orElse(null);
    if (key == null) {
      return AttestationVerdict.failed("apple_unknown_key");
    }
    try {
      var authData = binary(assertion.path("authenticatorData"), "assertion_authdata");
      var signature = binary(assertion.path("signature"), "assertion_signature");
      var clientDataHash =
          AttestationBinding.sha256(binding.clientData().getBytes(StandardCharsets.UTF_8));
      var nonce = AttestationBinding.sha256(concat(authData, clientDataHash));
      var verifier = Signature.getInstance("SHA256withECDSA");
      verifier.initVerify(
          KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(key.getPublicKey())));
      verifier.update(nonce);
      if (!verifier.verify(signature)) {
        return AttestationVerdict.failed("apple_signature");
      }
      var data = AuthenticatorData.parseAssertion(authData);
      checkAppId(data);
      if (!key.advance(data.counter(), clock.instant())) {
        return AttestationVerdict.failed("apple_counter");
      }
      return AttestationVerdict.passed();
    } catch (InvalidAttestation e) {
      return AttestationVerdict.failed("apple_" + e.getMessage());
    } catch (GeneralSecurityException e) {
      return AttestationVerdict.failed("apple_signature");
    }
  }

  private void checkAppId(AuthenticatorData data) throws InvalidAttestation {
    var expected = AttestationBinding.sha256(settings.appId().getBytes(StandardCharsets.UTF_8));
    if (!MessageDigest.isEqual(expected, data.rpIdHash())) {
      throw new InvalidAttestation("app_id");
    }
  }

  private void validateChain(java.util.List<X509Certificate> chain) throws InvalidAttestation {
    try {
      var path = CertificateFactory.getInstance("X.509").generateCertPath(chain);
      var parameters = new PKIXParameters(Set.of(new TrustAnchor(root, null)));
      parameters.setRevocationEnabled(false);
      parameters.setDate(Date.from(clock.instant()));
      CertPathValidator.getInstance("PKIX").validate(path, parameters);
    } catch (GeneralSecurityException e) {
      throw new InvalidAttestation("attestation_chain");
    }
  }

  private java.util.List<X509Certificate> certificates(JsonNode x5c) throws InvalidAttestation {
    if (!x5c.isArray() || x5c.size() < 2) {
      throw new InvalidAttestation("attestation_x5c");
    }
    var chain = new ArrayList<X509Certificate>();
    try {
      var factory = CertificateFactory.getInstance("X.509");
      for (var node : x5c) {
        chain.add(
            (X509Certificate)
                factory.generateCertificate(new ByteArrayInputStream(binary(node, "x5c"))));
      }
    } catch (GeneralSecurityException e) {
      throw new InvalidAttestation("attestation_x5c");
    }
    return chain;
  }

  /** The nonce in the credential certificate: {@code SEQUENCE { [1] EXPLICIT OCTET STRING }}. */
  private static byte[] certificateNonce(X509Certificate credential) throws InvalidAttestation {
    var extension = credential.getExtensionValue(NONCE_EXTENSION);
    if (extension == null) {
      throw new InvalidAttestation("attestation_nonce_missing");
    }
    try {
      var sequence =
          ASN1Sequence.getInstance(
              ASN1Primitive.fromByteArray(ASN1OctetString.getInstance(extension).getOctets()));
      var tagged = ASN1TaggedObject.getInstance(sequence.getObjectAt(0));
      if (tagged.getTagNo() != 1) {
        throw new InvalidAttestation("attestation_nonce_format");
      }
      return ASN1OctetString.getInstance(tagged.getExplicitBaseObject()).getOctets();
    } catch (IOException | IllegalArgumentException | IllegalStateException e) {
      throw new InvalidAttestation("attestation_nonce_format");
    }
  }

  /** The key as an uncompressed point, {@code 04 || X || Y}, which App Attest hashes as key id. */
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

  private static byte[] binary(JsonNode node, String reason) throws InvalidAttestation {
    try {
      if (node.isBinary()) {
        return node.binaryValue();
      }
    } catch (IOException e) {
      // Falls through.
    }
    throw new InvalidAttestation(reason);
  }

  private static byte[] decode(String base64, String reason) throws InvalidAttestation {
    try {
      return base64.indexOf('-') >= 0 || base64.indexOf('_') >= 0
          ? Base64.getUrlDecoder().decode(base64)
          : Base64.getDecoder().decode(base64);
    } catch (IllegalArgumentException e) {
      throw new InvalidAttestation(reason);
    }
  }

  private static byte[] concat(byte[] first, byte[] second) {
    var out = Arrays.copyOf(first, first.length + second.length);
    System.arraycopy(second, 0, out, first.length, second.length);
    return out;
  }

  private static X509Certificate loadRoot(String configuredPem) {
    try {
      if (configuredPem != null && !configuredPem.isBlank()) {
        return parse(configuredPem.getBytes(StandardCharsets.US_ASCII));
      }
      byte[] pem;
      try (var in = new ClassPathResource(APPLE_ROOT).getInputStream()) {
        pem = in.readAllBytes();
      }
      var certificate = parse(pem);
      var digest =
          HexFormat.of()
              .formatHex(MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()));
      if (!APPLE_ROOT_SHA256.equals(digest)) {
        throw new IllegalStateException(APPLE_ROOT + " is not Apple's App Attestation Root CA");
      }
      return certificate;
    } catch (IOException | GeneralSecurityException e) {
      throw new IllegalStateException("Cannot read the Apple App Attestation Root CA", e);
    }
  }

  private static X509Certificate parse(byte[] pem) throws GeneralSecurityException {
    return (X509Certificate)
        CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(pem));
  }

  /**
   * The parts of WebAuthn authenticator data that App Attest uses.
   *
   * @param rpIdHash SHA-256 of the App ID
   * @param counter the signature counter
   * @param aaguid the environment, in attestations only
   * @param credentialId the key id, in attestations only
   */
  record AuthenticatorData(byte[] rpIdHash, long counter, byte[] aaguid, byte[] credentialId) {

    static AuthenticatorData parseAssertion(byte[] data) throws InvalidAttestation {
      if (data.length < 37) {
        throw new InvalidAttestation("authdata_length");
      }
      return new AuthenticatorData(
          Arrays.copyOfRange(data, 0, 32), counter(data), new byte[0], new byte[0]);
    }

    static AuthenticatorData parse(byte[] data) throws InvalidAttestation {
      if (data.length < 55) {
        throw new InvalidAttestation("authdata_length");
      }
      var length = ((data[53] & 0xff) << 8) | (data[54] & 0xff);
      if (data.length < 55 + length) {
        throw new InvalidAttestation("authdata_length");
      }
      return new AuthenticatorData(
          Arrays.copyOfRange(data, 0, 32),
          counter(data),
          Arrays.copyOfRange(data, 37, 53),
          Arrays.copyOfRange(data, 55, 55 + length));
    }

    private static long counter(byte[] data) {
      return ByteBuffer.wrap(data, 33, 4).getInt() & 0xffffffffL;
    }
  }
}
