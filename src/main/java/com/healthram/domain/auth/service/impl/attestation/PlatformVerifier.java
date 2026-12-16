/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.healthram.domain.auth.dto.request.AttestationRequest;
import com.healthram.domain.auth.enums.DevicePlatform;

/** Checks one platform's proof that a request comes from the genuine app or a person. */
interface PlatformVerifier {

  /**
   * Returns the platform this verifier checks.
   *
   * @return the platform
   */
  DevicePlatform platform();

  /**
   * Reports whether the platform is set up.
   *
   * @return {@code true} if its settings are present
   */
  boolean isConfigured();

  /**
   * Checks a proof. The challenge was already used up by the caller.
   *
   * @param request the proof
   * @param binding the challenge and mobile number it must be bound to
   * @param clientIp the client's IP address, or {@code null}
   * @return the verdict; never throws for a bad proof
   */
  AttestationVerdict verify(
      AttestationRequest request, AttestationBinding binding, String clientIp);

  /**
   * Returns an HTTP client for a provider's API with connect and read timeouts.
   *
   * @param baseUrl the API address
   * @param timeout the timeout
   * @return the client
   */
  static RestClient restClient(URI baseUrl, Duration timeout) {
    var factory =
        new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(timeout).build());
    factory.setReadTimeout(timeout);
    return RestClient.builder().baseUrl(baseUrl.toString()).requestFactory(factory).build();
  }
}
