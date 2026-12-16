/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import com.healthram.domain.auth.config.AttestationProperties;
import com.healthram.domain.auth.enums.AttestationMode;
import com.healthram.support.AppAttestFixture;

/** Attestation settings for unit tests. */
final class AttestationSettings {

  static final String PACKAGE = "in.healthram.app";

  /** A signing-certificate digest as Play Console shows it. */
  static final String CERTIFICATE_HEX =
      "AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89";

  private AttestationSettings() {}

  /**
   * Returns settings with every platform set up except the Play Integrity service account.
   *
   * @param mode the mode
   * @param rootPem the App Attest root, or {@code null} for Apple's
   * @param allowDevelopment whether development App Attest keys are accepted
   * @return the settings
   */
  static AttestationProperties of(AttestationMode mode, String rootPem, boolean allowDevelopment) {
    return new AttestationProperties(
        mode,
        Duration.ofMinutes(5),
        60,
        Duration.ofSeconds(2),
        new AttestationProperties.Android(
            PACKAGE,
            List.of(CERTIFICATE_HEX),
            "MEETS_DEVICE_INTEGRITY",
            Duration.ofMinutes(5),
            null,
            URI.create("http://127.0.0.1:9")),
        new AttestationProperties.Apple(
            AppAttestFixture.TEAM_ID, AppAttestFixture.BUNDLE_ID, allowDevelopment, rootPem),
        new AttestationProperties.Web(
            "secret", List.of("app.healthram.in"), URI.create("http://127.0.0.1:9")));
  }
}
