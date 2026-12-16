/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * A {@link Clock} that tests can move forward, to check token expiry and session timeouts without
 * waiting. Starts at the real current time.
 */
public class MutableClock extends Clock {

  private volatile Instant now = Instant.now();

  /** {@inheritDoc} */
  @Override
  public ZoneId getZone() {
    return ZoneOffset.UTC;
  }

  /** {@inheritDoc} */
  @Override
  public Clock withZone(ZoneId zone) {
    return this;
  }

  /** {@inheritDoc} */
  @Override
  public Instant instant() {
    return now;
  }

  /**
   * Moves the clock forward.
   *
   * @param duration how far
   */
  public void advance(Duration duration) {
    now = now.plus(duration);
  }

  /**
   * Moves the clock to a given time.
   *
   * @param instant the new time
   */
  public void set(Instant instant) {
    now = instant;
  }

  /** Resets the clock to the real current time. */
  public void reset() {
    now = Instant.now();
  }
}
