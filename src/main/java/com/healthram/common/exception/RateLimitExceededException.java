/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import java.time.Duration;
import java.util.Objects;

/**
 * Thrown when a caller must wait before retrying: a rate limit was hit, an OTP was requested too
 * soon, or OTP sign-in is locked.
 *
 * <p>{@link GlobalExceptionHandler} reports it with a {@code Retry-After} header (RFC 9110
 * §10.2.3).
 */
public class RateLimitExceededException extends HealthRamException {

  private final transient Duration retryAfter;

  /**
   * Creates the exception.
   *
   * @param errorCode the error to report, normally one with status 429
   * @param retryAfter how long the caller must wait; rounded up to whole seconds in the response
   * @param messageArgs arguments substituted into the localized client message
   */
  public RateLimitExceededException(
      ErrorCode errorCode, Duration retryAfter, Object... messageArgs) {
    super(errorCode, messageArgs);
    this.retryAfter = Objects.requireNonNull(retryAfter, "retryAfter");
  }

  /**
   * Returns how long the caller must wait before retrying.
   *
   * @return the wait duration
   */
  public Duration getRetryAfter() {
    return retryAfter;
  }

  /**
   * Returns the wait duration in whole seconds, rounded up and at least one.
   *
   * @return seconds to put in the {@code Retry-After} header
   */
  public long retryAfterSeconds() {
    long seconds = retryAfter.toSeconds() + (retryAfter.toNanosPart() > 0 ? 1 : 0);
    return Math.max(1, seconds);
  }
}
