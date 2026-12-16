/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.domain.auth.config.AttestationProperties;
import com.healthram.domain.auth.dto.request.AttestationRequest;
import com.healthram.domain.auth.enums.DevicePlatform;

import lombok.extern.slf4j.Slf4j;

/**
 * Google Play Integrity, standard request. The app asks for a token with {@code requestHash} set to
 * the hash the server gave it; the server decodes the token with Google and checks that:
 *
 * <ul>
 *   <li>the token was made for this app, this challenge and this mobile number, recently;
 *   <li>the app is the one installed from Google Play, signed with our certificate;
 *   <li>the device passes Google's integrity check (a real, unmodified Android phone).
 * </ul>
 */
@Slf4j
@Component
class PlayIntegrityVerifier implements PlatformVerifier {

  private static final String SCOPE = "https://www.googleapis.com/auth/playintegrity";

  /** A token stamped a little in the future is allowed for clock differences. */
  private static final Duration CLOCK_SKEW = Duration.ofMinutes(1);

  private final AttestationProperties.Android settings;
  private final Set<String> certificates;
  private final RestClient http;
  private final GoogleAccessTokens accessTokens;
  private final Clock clock;

  PlayIntegrityVerifier(AttestationProperties properties, ObjectMapper mapper, Clock clock) {
    this.settings = properties.android();
    this.certificates = certificateDigests(settings.certificateSha256());
    this.http = PlatformVerifier.restClient(settings.apiUrl(), properties.timeout());
    this.accessTokens =
        settings.isConfigured()
            ? new GoogleAccessTokens(
                settings.serviceAccountJson(), SCOPE, properties.timeout(), mapper, clock)
            : null;
    this.clock = clock;
    if (settings.isConfigured() && certificates.isEmpty()) {
      log.warn(
          "Play Integrity: ANDROID_CERT_SHA256 is not set, so the app signing certificate is not"
              + " checked. Set it from Play Console, Test and release, App integrity.");
    }
  }

  @Override
  public DevicePlatform platform() {
    return DevicePlatform.ANDROID;
  }

  @Override
  public boolean isConfigured() {
    return accessTokens != null;
  }

  @Override
  public AttestationVerdict verify(
      AttestationRequest request, AttestationBinding binding, String clientIp) {
    JsonNode payload;
    try {
      var answer =
          http.post()
              .uri("/v1/{packageName}:decodeIntegrityToken", settings.packageName())
              .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokens.token())
              .contentType(MediaType.APPLICATION_JSON)
              .body(Map.of("integrity_token", request.token()))
              .retrieve()
              .body(JsonNode.class);
      payload = answer == null ? null : answer.path("tokenPayloadExternal");
    } catch (RestClientResponseException e) {
      // 400: the token is not a valid Play Integrity token for this app.
      return e.getStatusCode().is4xxClientError() && e.getStatusCode().value() != 429
          ? AttestationVerdict.failed("play_invalid_token")
          : AttestationVerdict.unavailable("play_http_" + e.getStatusCode().value());
    } catch (RestClientException | IllegalStateException e) {
      return AttestationVerdict.unavailable("play_unreachable");
    }
    if (payload == null || payload.isMissingNode()) {
      return AttestationVerdict.failed("play_empty_payload");
    }
    return check(payload, binding);
  }

  /**
   * Checks a decoded token payload.
   *
   * @param payload {@code tokenPayloadExternal}
   * @param binding what the token must be bound to
   * @return the verdict
   */
  AttestationVerdict check(JsonNode payload, AttestationBinding binding) {
    var details = payload.path("requestDetails");
    if (!settings.packageName().equals(details.path("requestPackageName").asText())) {
      return AttestationVerdict.failed("play_package");
    }
    if (!binding.requestHash().equals(details.path("requestHash").asText())) {
      return AttestationVerdict.failed("play_binding");
    }
    var issued = Instant.ofEpochMilli(details.path("timestampMillis").asLong(0));
    var now = clock.instant();
    if (issued.isBefore(now.minus(settings.maxTokenAge()))
        || issued.isAfter(now.plus(CLOCK_SKEW))) {
      return AttestationVerdict.failed("play_stale");
    }
    var app = payload.path("appIntegrity");
    if (!"PLAY_RECOGNIZED".equals(app.path("appRecognitionVerdict").asText())) {
      return AttestationVerdict.failed("play_app_not_recognized");
    }
    if (!settings.packageName().equals(app.path("packageName").asText())) {
      return AttestationVerdict.failed("play_package");
    }
    if (!certificates.isEmpty() && !anyMatch(app.path("certificateSha256Digest"), certificates)) {
      return AttestationVerdict.failed("play_certificate");
    }
    var device = payload.path("deviceIntegrity").path("deviceRecognitionVerdict");
    if (!anyMatch(device, Set.of(settings.requiredDeviceVerdict()))) {
      return AttestationVerdict.failed("play_device");
    }
    return AttestationVerdict.passed();
  }

  private static boolean anyMatch(JsonNode values, Set<String> accepted) {
    for (var value : values) {
      if (accepted.contains(value.asText())) {
        return true;
      }
    }
    return false;
  }

  /**
   * Converts the digests from Play Console (hex, with or without colons) to the form in the verdict
   * (Base64url without padding).
   */
  private static Set<String> certificateDigests(List<String> configured) {
    if (configured == null) {
      return Set.of();
    }
    return configured.stream()
        .map(String::strip)
        .filter(digest -> !digest.isEmpty())
        .map(digest -> HexFormat.of().parseHex(digest.replace(":", "").toLowerCase()))
        .map(bytes -> Base64.getUrlEncoder().withoutPadding().encodeToString(bytes))
        .collect(Collectors.toUnmodifiableSet());
  }
}
