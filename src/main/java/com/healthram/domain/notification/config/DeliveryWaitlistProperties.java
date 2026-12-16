/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.config;

import java.time.Duration;
import java.time.LocalTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The "delivery has started" SMS job (screen 1.9), bound from {@code
 * healthram.notification.delivery-waitlist.*}.
 *
 * @param enabled whether the job runs on a schedule; off in tests, which run it by hand
 * @param interval the pause between runs
 * @param batchSize the most messages one run sends
 * @param sendFrom the earliest time of day to send, India time
 * @param sendUntil the time of day to stop sending, India time
 * @param maxAttempts after this many failed attempts a message is given up
 * @param lease how long a claimed message is reserved for the instance sending it
 * @param retryBackoff the wait after the first failure; doubled after each further one
 * @param maxRetryBackoff the longest wait between attempts
 */
@Validated
@ConfigurationProperties(prefix = "healthram.notification.delivery-waitlist")
public record DeliveryWaitlistProperties(
    boolean enabled,
    @NotNull Duration interval,
    @Min(1) @Max(1000) int batchSize,
    @NotNull LocalTime sendFrom,
    @NotNull LocalTime sendUntil,
    @Min(1) @Max(20) int maxAttempts,
    @NotNull Duration lease,
    @NotNull Duration retryBackoff,
    @NotNull Duration maxRetryBackoff) {

  /**
   * Startup check that the sending window is a daytime window.
   *
   * @return {@code true} if it starts before it ends
   */
  @AssertTrue(message = "send-from must be before send-until")
  public boolean isSendingWindowValid() {
    return sendFrom == null || sendUntil == null || sendFrom.isBefore(sendUntil);
  }

  /**
   * Returns the wait before the next attempt.
   *
   * @param failedAttempts how many attempts have failed, from 1
   * @return {@code retryBackoff × 2^(failedAttempts − 1)}, at most {@code maxRetryBackoff}
   */
  public Duration backoffAfter(int failedAttempts) {
    var wait = retryBackoff.multipliedBy(1L << Math.min(Math.max(failedAttempts - 1, 0), 20));
    return wait.compareTo(maxRetryBackoff) > 0 ? maxRetryBackoff : wait;
  }

  /**
   * Whether messages may be sent at this time of day.
   *
   * @param timeOfDay the time in India
   * @return {@code true} inside the sending window
   */
  public boolean isSendingTime(LocalTime timeOfDay) {
    return !timeOfDay.isBefore(sendFrom) && timeOfDay.isBefore(sendUntil);
  }
}
