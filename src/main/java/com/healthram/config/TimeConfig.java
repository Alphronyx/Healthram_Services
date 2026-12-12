/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the application {@link Clock}.
 *
 * <p>Code that needs the current time takes a {@code Clock} instead of calling {@code
 * Instant.now()}, so that tests can control time (token expiry, lockouts, session timeouts).
 */
@Configuration
public class TimeConfig {

  /**
   * Returns the system clock in UTC.
   *
   * @return the clock
   */
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
