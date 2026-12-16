/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.domain.auth.config.AttestationProperties;
import com.healthram.domain.auth.dto.request.AttestationRequest;
import com.healthram.domain.auth.enums.DevicePlatform;

/**
 * Cloudflare Turnstile on the patient website. The page renders the widget with {@code action =
 * "send_otp"} and {@code cData = requestHash}; the server checks the token with Cloudflare. A token
 * is valid once and for 5 minutes.
 */
@Component
class TurnstileVerifier implements PlatformVerifier {

  /** The action the website sets on the widget for "Send OTP". */
  static final String ACTION = "send_otp";

  private final AttestationProperties.Web settings;
  private final RestClient http;

  TurnstileVerifier(AttestationProperties properties) {
    this.settings = properties.web();
    this.http = PlatformVerifier.restClient(settings.apiUrl(), properties.timeout());
  }

  @Override
  public DevicePlatform platform() {
    return DevicePlatform.WEB;
  }

  @Override
  public boolean isConfigured() {
    return settings.isConfigured();
  }

  @Override
  public AttestationVerdict verify(
      AttestationRequest request, AttestationBinding binding, String clientIp) {
    var form = new LinkedMultiValueMap<String, String>();
    form.add("secret", settings.secretKey());
    form.add("response", request.token());
    if (clientIp != null) {
      form.add("remoteip", clientIp);
    }
    JsonNode answer;
    try {
      answer =
          http.post()
              .uri("/turnstile/v0/siteverify")
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .retrieve()
              .body(JsonNode.class);
    } catch (RestClientResponseException e) {
      return AttestationVerdict.unavailable("turnstile_http_" + e.getStatusCode().value());
    } catch (RestClientException e) {
      return AttestationVerdict.unavailable("turnstile_unreachable");
    }
    if (answer == null) {
      return AttestationVerdict.unavailable("turnstile_empty");
    }
    if (!answer.path("success").asBoolean(false)) {
      var codes = errorCodes(answer);
      return codes.contains("internal-error")
          ? AttestationVerdict.unavailable("turnstile_internal_error")
          : AttestationVerdict.failed("turnstile_" + String.join("+", codes));
    }
    if (!settings.hostnames().contains(answer.path("hostname").asText())) {
      return AttestationVerdict.failed("turnstile_hostname");
    }
    if (!ACTION.equals(answer.path("action").asText())) {
      return AttestationVerdict.failed("turnstile_action");
    }
    if (!binding.requestHash().equals(answer.path("cdata").asText())) {
      return AttestationVerdict.failed("turnstile_binding");
    }
    return AttestationVerdict.passed();
  }

  private static List<String> errorCodes(JsonNode answer) {
    var codes = new java.util.ArrayList<String>();
    answer.path("error-codes").forEach(code -> codes.add(code.asText()));
    return codes.isEmpty() ? List.of("rejected") : codes;
  }
}
