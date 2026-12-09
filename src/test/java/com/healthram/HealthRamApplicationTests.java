/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Context load smoke test.
 *
 * <p>Uses the {@code test} profile which substitutes H2 for PostgreSQL and excludes Redis / Kafka
 * auto-configurations. No external services needed.
 */
@SpringBootTest
@ActiveProfiles("test")
class HealthRamApplicationTests {

  @Test
  void contextLoads() {
    // Verifies that the Spring application context starts without errors.
  }
}
