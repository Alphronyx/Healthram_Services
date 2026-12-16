/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.domain.auth.enums.AttestationMode;
import com.healthram.support.AppAttestFixture;
import com.healthram.support.AppAttestFixture.Options;

/**
 * Apple App Attest key attestation, against a test certificate authority standing in for Apple's.
 * Assertions are checked end to end in {@code AppAttestationTest}.
 */
class AppAttestVerifierTest {

  private static final String CHALLENGE = "server-challenge-0123456789";

  private final AppAttestFixture apple = new AppAttestFixture();

  private AppAttestVerifier verifier(boolean allowDevelopment) {
    return new AppAttestVerifier(
        AttestationSettings.of(AttestationMode.ENFORCE, apple.rootPem(), allowDevelopment),
        null,
        null,
        Clock.systemUTC());
  }

  @Test
  @DisplayName("a valid attestation gives the key to store")
  void valid() throws Exception {
    var key = apple.newKey();

    var attested =
        verifier(false).attest(key.keyId(), key.attestation(CHALLENGE, Options.VALID), CHALLENGE);

    assertThat(attested.keyId()).isEqualTo(key.keyId());
    assertThat(attested.development()).isFalse();
    assertThat(attested.publicKey()).isNotEmpty();
    assertThat(attested.receipt()).isNotEmpty();
  }

  @Test
  @DisplayName("the attestation must be for the challenge the server issued")
  void otherChallenge() {
    var key = apple.newKey();
    var attestation = key.attestation(CHALLENGE, new Options(appId(), 0, false, false, true));

    assertRejected(verifier(false), key.keyId(), attestation, "attestation_nonce");
  }

  @Test
  @DisplayName("the certificates must lead to the App Attestation root")
  void otherAuthority() {
    var key = apple.newKey();
    var attestation = key.attestation(CHALLENGE, new Options(appId(), 0, false, true, false));

    assertRejected(verifier(false), key.keyId(), attestation, "attestation_chain");
  }

  @Test
  @DisplayName("the key must belong to the HealthRam app")
  void otherApp() {
    var key = apple.newKey();
    var attestation =
        key.attestation(
            CHALLENGE, new Options("OTHERTEAM.com.example.app", 0, false, false, false));

    assertRejected(verifier(false), key.keyId(), attestation, "app_id");
  }

  @Test
  @DisplayName("a new key's counter starts at 0")
  void counter() {
    var key = apple.newKey();
    var attestation = key.attestation(CHALLENGE, new Options(appId(), 3, false, false, false));

    assertRejected(verifier(false), key.keyId(), attestation, "attestation_counter");
  }

  @Test
  @DisplayName("the key id sent must be the attested key's")
  void otherKeyId() {
    var attestation = apple.newKey().attestation(CHALLENGE, Options.VALID);

    assertRejected(verifier(false), apple.newKey().keyId(), attestation, "attestation_keyid");
  }

  @Test
  @DisplayName("development builds are refused unless allowed")
  void development() throws Exception {
    var key = apple.newKey();
    var attestation = key.attestation(CHALLENGE, new Options(appId(), 0, true, false, false));

    assertRejected(verifier(false), key.keyId(), attestation, "attestation_environment");
    assertThat(verifier(true).attest(key.keyId(), attestation, CHALLENGE).development()).isTrue();
  }

  @Test
  @DisplayName("something that is not an attestation is refused")
  void garbage() throws Exception {
    var key = apple.newKey();

    var otherFormat =
        java.util.Base64.getEncoder()
            .encodeToString(
                new com.fasterxml.jackson.dataformat.cbor.databind.CBORMapper()
                    .writeValueAsBytes(java.util.Map.of("fmt", "packed")));

    assertRejected(verifier(false), key.keyId(), otherFormat, "attestation_format");
    assertRejected(verifier(false), key.keyId(), "%%%", "attestation_encoding");
    assertRejected(
        verifier(false), "AAAA", key.attestation(CHALLENGE, Options.VALID), "keyid_length");
  }

  @Test
  @DisplayName("Apple's root CA ships with the application and matches its pinned digest")
  void appleRoot() {
    assertThatNoException()
        .isThrownBy(
            () ->
                new AppAttestVerifier(
                    AttestationSettings.of(AttestationMode.ENFORCE, null, false),
                    null,
                    null,
                    Clock.systemUTC()));
  }

  private static String appId() {
    return AppAttestFixture.TEAM_ID + "." + AppAttestFixture.BUNDLE_ID;
  }

  private static void assertRejected(
      AppAttestVerifier verifier, String keyId, String attestation, String reason) {
    assertThatThrownBy(() -> verifier.attest(keyId, attestation, CHALLENGE))
        .isInstanceOf(AppAttestVerifier.InvalidAttestation.class)
        .hasMessage(reason);
  }
}
