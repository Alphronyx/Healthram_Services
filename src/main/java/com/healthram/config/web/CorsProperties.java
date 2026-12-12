/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.web;

import java.time.Duration;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cross-origin settings for browser clients, bound from {@code healthram.cors.*}.
 *
 * <p>Mobile apps are not subject to CORS. Credentials (cookies) are never allowed, because the API
 * authenticates with bearer tokens only.
 *
 * @param allowedOrigins exact origins of the web front ends, for example {@code
 *     https://admin.healthram.in}; wildcards are rejected
 * @param allowedMethods allowed HTTP methods
 * @param allowedHeaders allowed request headers
 * @param exposedHeaders response headers readable by browser code
 * @param maxAge how long browsers may cache a pre-flight response
 */
@Validated
@ConfigurationProperties(prefix = "healthram.cors")
public record CorsProperties(
    @NotNull List<String> allowedOrigins,
    @NotEmpty List<String> allowedMethods,
    @NotEmpty List<String> allowedHeaders,
    List<String> exposedHeaders,
    @NotNull Duration maxAge) {

  /**
   * Startup check that no origin is a wildcard.
   *
   * @return {@code true} if every origin is explicit
   */
  @AssertTrue(
      message = "healthram.cors.allowed-origins must list exact origins; '*' is not allowed")
  public boolean isEveryOriginExplicit() {
    return allowedOrigins == null || allowedOrigins.stream().noneMatch(o -> o.contains("*"));
  }
}
