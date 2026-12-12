/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.ApplicationListener;

/**
 * HealthRam service entry point.
 *
 * <p>Every {@code @ConfigurationProperties} record under {@code com.healthram} is registered and
 * validated at startup. Virtual threads are enabled with {@code spring.threads.virtual.enabled}.
 *
 * <p>A profile must be chosen explicitly ({@code SPRING_PROFILES_ACTIVE}); there is no default, so
 * a deployment can never fall back to development settings. For local development run {@code
 * LocalDevApplication} (IntelliJ: "HealthRam (local)"), which also starts the local services.
 */
@SpringBootApplication
@ConfigurationPropertiesScan("com.healthram")
public class HealthRamApplication {

  /**
   * Starts the application.
   *
   * @param args command-line arguments
   */
  public static void main(String[] args) {
    var app = new SpringApplication(HealthRamApplication.class);
    app.addListeners(requireActiveProfile());
    app.run(args);
  }

  /** Stops startup with instructions when no profile is active, before any bean fails obscurely. */
  private static ApplicationListener<ApplicationEnvironmentPreparedEvent> requireActiveProfile() {
    return event -> {
      if (event.getEnvironment().getActiveProfiles().length == 0) {
        throw new IllegalStateException(
            """
            No Spring profile is active.
              Local development: run "HealthRam (local)" in IntelliJ (class LocalDevApplication \
            in src/test), or: mvn spring-boot:test-run
              Servers: set SPRING_PROFILES_ACTIVE (for example prod)""");
      }
    };
  }
}
