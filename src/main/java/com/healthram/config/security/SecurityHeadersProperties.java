/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * HTTP security-header settings, bound from {@code healthram.security.headers.*}.
 *
 * @param contentSecurityPolicy the {@code Content-Security-Policy}; a JSON API needs {@code
 *     default-src 'none'; frame-ancestors 'none'}. Local profiles relax it for Swagger UI
 * @param hstsMaxAge the {@code Strict-Transport-Security} max-age; sent on HTTPS requests only
 */
@Validated
@ConfigurationProperties(prefix = "healthram.security.headers")
public record SecurityHeadersProperties(
    @NotBlank String contentSecurityPolicy, @NotNull Duration hstsMaxAge) {}
