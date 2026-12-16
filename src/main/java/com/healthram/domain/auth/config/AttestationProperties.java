/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.config;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import com.healthram.domain.auth.enums.AttestationMode;

/**
 * Proof that a request to send a sign-in OTP comes from the genuine HealthRam app on a real phone,
 * or from a person on the website, and not from a script that spends SMS credit (SMS pumping).
 * Bound from {@code healthram.attestation.*}.
 *
 * <ul>
 *   <li>Android: Google Play Integrity (standard request).
 *   <li>iOS: Apple App Attest.
 *   <li>Website: Cloudflare Turnstile.
 * </ul>
 *
 * <p>Roll out with {@code mode}: {@code off}, then {@code monitor} (verify and record, never block)
 * until the apps that send proofs are widely installed, then {@code enforce}.
 *
 * @param mode whether proofs are ignored, recorded or required
 * @param challengeTtl how long a challenge from {@code /v1/auth/attestation/challenge} is valid
 * @param maxChallengesPerIpPerHour challenges and App Attest key registrations per client IP per
 *     hour
 * @param timeout connect and read timeout for Google and Cloudflare
 * @param android Play Integrity settings
 * @param apple App Attest settings
 * @param web Turnstile settings
 */
@Validated
@ConfigurationProperties(prefix = "healthram.attestation")
public record AttestationProperties(
    @NotNull AttestationMode mode,
    @NotNull Duration challengeTtl,
    @Min(1) int maxChallengesPerIpPerHour,
    @NotNull Duration timeout,
    @Valid @NotNull Android android,
    @Valid @NotNull Apple apple,
    @Valid @NotNull Web web) {

  /**
   * In {@code enforce} mode every platform must be set up: an app without a way to prove itself
   * could not sign in at all.
   *
   * @return {@code true} if consistent
   */
  @AssertTrue(
      message =
          "healthram.attestation.mode=enforce needs android, apple and web settings: see"
              + " docs/backend-design/app-attestation.md")
  public boolean isEnforceConfigured() {
    return mode != AttestationMode.ENFORCE
        || (android.isConfigured() && apple.isConfigured() && web.isConfigured());
  }

  /**
   * Google Play Integrity, standard request. The app passes the request hash given by the server as
   * {@code requestHash}; the server decodes the token with Google.
   *
   * @param packageName the app's package name, for example {@code in.healthram.app}
   * @param certificateSha256 SHA-256 digests of the app signing certificates (Play Console, App
   *     integrity), hex with or without colons; empty to skip the check
   * @param requiredDeviceVerdict the device verdict required, normally {@code
   *     MEETS_DEVICE_INTEGRITY}
   * @param maxTokenAge how old a token may be
   * @param serviceAccountJson the Google Cloud service-account key (JSON) with the Play Integrity
   *     API enabled; a secret
   * @param apiUrl the Play Integrity API address
   */
  public record Android(
      String packageName,
      List<String> certificateSha256,
      @NotBlank String requiredDeviceVerdict,
      @NotNull Duration maxTokenAge,
      String serviceAccountJson,
      @NotNull URI apiUrl) {

    /**
     * Reports whether Play Integrity can be checked.
     *
     * @return {@code true} if the package name and service account are set
     */
    public boolean isConfigured() {
      return isSet(packageName) && isSet(serviceAccountJson);
    }
  }

  /**
   * Apple App Attest. The app attests a Secure Enclave key once (screen 1.2, first time) and signs
   * each request with it.
   *
   * @param teamId the Apple developer team id
   * @param bundleId the app's bundle id
   * @param allowDevelopment whether keys from development builds are accepted; never in production
   * @param rootCertificate the Apple App Attestation Root CA, PEM; empty for the one shipped with
   *     the application
   */
  public record Apple(
      String teamId, String bundleId, boolean allowDevelopment, String rootCertificate) {

    /**
     * Reports whether App Attest can be checked.
     *
     * @return {@code true} if the team and bundle ids are set
     */
    public boolean isConfigured() {
      return isSet(teamId) && isSet(bundleId);
    }

    /**
     * Returns the App ID that App Attest keys are bound to.
     *
     * @return {@code teamId.bundleId}
     */
    public String appId() {
      return teamId + "." + bundleId;
    }
  }

  /**
   * Cloudflare Turnstile on the patient website.
   *
   * @param secretKey the site's secret key; a secret
   * @param hostnames the website host names a token may come from
   * @param apiUrl the Turnstile API address
   */
  public record Web(String secretKey, List<String> hostnames, @NotNull URI apiUrl) {

    /**
     * Reports whether Turnstile can be checked.
     *
     * @return {@code true} if the secret key and host names are set
     */
    public boolean isConfigured() {
      return isSet(secretKey) && hostnames != null && !hostnames.isEmpty();
    }
  }

  private static boolean isSet(String value) {
    return value != null && !value.isBlank();
  }
}
