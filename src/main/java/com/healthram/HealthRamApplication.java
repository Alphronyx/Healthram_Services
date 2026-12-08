/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * HealthRam service entry point.
 *
 * <p>Runs the Spring Boot application with:
 *
 * <ul>
 *   <li>JPA auditing – populates {@code createdAt}, {@code updatedAt}, {@code createdBy},
 *       {@code updatedBy} on every {@code AuditableEntity}.
 *   <li>Scheduling – required for OTP expiry cleanup and dose-reminder jobs.
 *   <li>Async – used by notification dispatch (SMS, WhatsApp, push).
 *   <li>Virtual threads – enabled via {@code spring.threads.virtual.enabled=true} in
 *       application.yml; maximises I/O throughput on Java 21.
 * </ul>
 */
@SpringBootApplication
@EnableJpaAuditing(auditorAwareRef = "securityContextAuditorAware")
@EnableScheduling
@EnableAsync
@ConfigurationPropertiesScan("com.healthram.config")
public class HealthRamApplication {

  public static void main(String[] args) {
    SpringApplication.run(HealthRamApplication.class, args);
  }
}
