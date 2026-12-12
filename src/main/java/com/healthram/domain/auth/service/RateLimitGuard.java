/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.time.Duration;

import org.springframework.stereotype.Component;

import com.healthram.common.exception.RateLimitExceededException;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.infrastructure.cache.RateLimiter;

import lombok.RequiredArgsConstructor;

/**
 * Applies hourly rate limits to unauthenticated auth endpoints and audits every rejection.
 *
 * <p>Limits per client IP slow down credential stuffing, OTP guessing across many numbers and SMS
 * pumping (attackers triggering paid SMS to premium numbers).
 */
@Component
@RequiredArgsConstructor
public class RateLimitGuard {

  private static final Duration WINDOW = Duration.ofHours(1);

  private final RateLimiter rateLimiter;
  private final SecurityAuditLogger auditLogger;

  /**
   * Counts one attempt by the client's IP address.
   *
   * @param action the action being limited, for example {@code otp-send}
   * @param limitPerHour attempts allowed per hour
   * @param client the client
   * @throws RateLimitExceededException if the limit is exceeded
   */
  public void perClientIp(String action, int limitPerHour, ClientContext client) {
    check(action + ":ip:" + client.ipAddress(), limitPerHour, client);
  }

  /**
   * Counts one attempt for a subject such as a mobile number.
   *
   * @param action the action being limited
   * @param subjectKey the hashed subject; never pass raw personal data
   * @param limitPerHour attempts allowed per hour
   * @param client the client, for the audit log
   * @throws RateLimitExceededException if the limit is exceeded
   */
  public void perSubject(String action, String subjectKey, int limitPerHour, ClientContext client) {
    check(action + ":subject:" + subjectKey, limitPerHour, client);
  }

  private void check(String key, int limitPerHour, ClientContext client) {
    try {
      rateLimiter.consume(key, limitPerHour, WINDOW);
    } catch (RateLimitExceededException e) {
      auditLogger.record(SecurityEvent.RATE_LIMITED, null, client, key.split(":", 2)[0]);
      throw e;
    }
  }
}
