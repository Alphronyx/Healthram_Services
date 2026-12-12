/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.infrastructure.cache;

import java.time.Duration;

import com.healthram.common.exception.RateLimitExceededException;

/** Limits how often an action may be performed per key, for example OTP requests per IP address. */
public interface RateLimiter {

  /**
   * Records one attempt and rejects it if the limit for the current window is exceeded.
   *
   * <p>Callers must not put personal data in {@code key}: hash it first (keys are visible to anyone
   * with Redis access).
   *
   * @param key identifies what is limited, for example {@code otp-send:ip:203.0.113.7}
   * @param limit maximum attempts allowed per window
   * @param window length of the fixed window
   * @throws RateLimitExceededException if this attempt exceeds {@code limit}
   */
  void consume(String key, int limit, Duration window);
}
