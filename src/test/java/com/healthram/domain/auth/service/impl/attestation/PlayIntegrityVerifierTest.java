/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.domain.auth.enums.AttestationMode;

/** The checks on a decoded Play Integrity verdict. */
class PlayIntegrityVerifierTest {

  private static final Instant NOW = Instant.parse("2026-12-15T06:00:00Z");
  private static final AttestationBinding BINDING =
      new AttestationBinding("challenge-123", "+919437000001");

  private final ObjectMapper mapper = new ObjectMapper();
  private final PlayIntegrityVerifier verifier =
      new PlayIntegrityVerifier(
          AttestationSettings.of(AttestationMode.ENFORCE, null, false),
          mapper,
          Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  @DisplayName("a genuine app on a genuine phone, for this request, passes")
  void passes() {
    assertThat(verifier.check(payload(Map.of()), BINDING).result())
        .isEqualTo(AttestationVerdict.Result.PASSED);
  }

  @Test
  @DisplayName("each failed check is refused with its own reason")
  void failures() {
    assertReason(Map.of("requestPackageName", "com.example.other"), "play_package");
    assertReason(Map.of("requestHash", BINDING.requestHash() + "x"), "play_binding");
    assertReason(
        Map.of("timestampMillis", NOW.minus(Duration.ofMinutes(6)).toEpochMilli()), "play_stale");
    assertReason(
        Map.of("timestampMillis", NOW.plus(Duration.ofMinutes(2)).toEpochMilli()), "play_stale");
    assertReason(
        Map.of("appRecognitionVerdict", "UNRECOGNIZED_VERSION"), "play_app_not_recognized");
    assertReason(Map.of("certificate", "AAAA"), "play_certificate");
    assertReason(Map.of("device", List.of("MEETS_BASIC_INTEGRITY")), "play_device");
    assertReason(Map.of("device", List.of()), "play_device");
  }

  @Test
  @DisplayName("a token for another mobile number does not pass")
  void otherNumber() {
    var other = new AttestationBinding("challenge-123", "+919437000002");

    assertThat(verifier.check(payload(Map.of()), other).reason()).isEqualTo("play_binding");
  }

  private void assertReason(Map<String, Object> change, String reason) {
    var verdict = verifier.check(payload(change), BINDING);
    assertThat(verdict.result()).isEqualTo(AttestationVerdict.Result.FAILED);
    assertThat(verdict.reason()).isEqualTo(reason);
  }

  /** A verdict as Google decodes it, with some values changed. */
  private JsonNode payload(Map<String, Object> change) {
    var certificate =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                HexFormat.of()
                    .parseHex(AttestationSettings.CERTIFICATE_HEX.replace(":", "").toLowerCase()));
    return mapper.valueToTree(
        Map.of(
            "requestDetails",
            Map.of(
                "requestPackageName",
                change.getOrDefault("requestPackageName", AttestationSettings.PACKAGE),
                "requestHash",
                change.getOrDefault("requestHash", BINDING.requestHash()),
                "timestampMillis",
                change.getOrDefault("timestampMillis", NOW.minusSeconds(10).toEpochMilli())),
            "appIntegrity",
            Map.of(
                "appRecognitionVerdict",
                change.getOrDefault("appRecognitionVerdict", "PLAY_RECOGNIZED"),
                "packageName",
                AttestationSettings.PACKAGE,
                "certificateSha256Digest",
                List.of(change.getOrDefault("certificate", certificate))),
            "deviceIntegrity",
            Map.of(
                "deviceRecognitionVerdict",
                change.getOrDefault("device", List.of("MEETS_DEVICE_INTEGRITY")))));
  }
}
