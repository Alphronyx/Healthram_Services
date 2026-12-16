/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.config;

import java.net.URI;
import java.time.Duration;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * How legal texts are served ({@code healthram.legal}).
 *
 * @param publicBaseUrl this API's public address, ending in the context path, for example {@code
 *     https://api.healthram.in/healthram/api/}; PDF links are built on it
 * @param cacheMaxAge how long apps and proxies may keep the latest version before asking again
 */
@Validated
@ConfigurationProperties("healthram.legal")
public record LegalDocumentProperties(
    @NotBlank @Pattern(regexp = "https?://\\S+", message = "must be an http(s) URL")
        String publicBaseUrl,
    @NotNull Duration cacheMaxAge) {

  /** Ends the base URL with a slash, so that paths resolve under it and not beside it. */
  public LegalDocumentProperties {
    if (publicBaseUrl != null && !publicBaseUrl.isBlank() && !publicBaseUrl.endsWith("/")) {
      publicBaseUrl = publicBaseUrl + "/";
    }
  }

  /**
   * Returns the address of a version's PDF.
   *
   * @param documentId the version
   * @return the full URL
   */
  public URI pdfUrl(UUID documentId) {
    return URI.create(publicBaseUrl).resolve("v1/legal-documents/" + documentId + "/pdf");
  }
}
