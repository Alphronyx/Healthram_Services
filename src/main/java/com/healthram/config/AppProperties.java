/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Root configuration properties for the HealthRam application.
 *
 * <p>All custom properties live under the {@code healthram.*} prefix. Environment variable
 * overrides use the standard Spring relaxed-binding rules (e.g. {@code
 * HEALTHRAM_SECURITY_JWT_SECRET_KEY}).
 */
@ConfigurationProperties(prefix = "healthram")
public record AppProperties(Security security, Aws aws, Cors cors) {

  /** JWT and OTP security configuration. */
  public record Security(
      /** Base64-encoded 256-bit HMAC-SHA key for JWT signing. */
      String jwtSecretKey,
      /** How many days a "keep me signed in" session lasts (default 7). */
      int sessionTtlDays,
      /** OTP validity in minutes (default 5). */
      int otpTtlMinutes,
      /** Minimum seconds before another OTP can be requested (default 30). */
      int otpResendDelaySeconds,
      /** Maximum wrong OTP attempts before lockout (default 3). */
      int otpMaxAttempts,
      /** Lock duration in minutes after max OTP failures (default 15). */
      int otpLockoutMinutes,
      /** Number of digits in the delivery OTP (default 4). */
      int deliveryOtpDigits,
      /** URL patterns that bypass JWT validation. */
      List<String> exemptedUrls) {}

  /** AWS configuration. */
  public record Aws(String region, S3 s3) {

    /** S3 configuration for prescription storage. */
    public record S3(
        /** S3 bucket name for prescriptions, invoices, and support attachments. */
        String bucket,
        /** Pre-signed URL expiry in minutes (default 60). */
        int presignedUrlTtlMinutes,
        /** Feature flag – disable in local dev to avoid real AWS calls. */
        boolean enabled) {}
  }

  /** CORS configuration. */
  public record Cors(
      List<String> allowedOrigins,
      List<String> allowedMethods,
      List<String> allowedHeaders,
      boolean allowCredentials,
      long maxAge) {}
}
