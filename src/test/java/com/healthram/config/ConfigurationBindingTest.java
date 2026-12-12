/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import com.healthram.common.security.Realm;
import com.healthram.config.security.JwtProperties;
import com.healthram.config.security.SecurityHeadersProperties;
import com.healthram.config.web.CorsProperties;
import com.healthram.domain.auth.config.AuthProperties;

/**
 * Loads the real {@code application*.yml} files and checks that the validated security settings
 * bind, and that a deployment without secrets refuses to start.
 */
class ConfigurationBindingTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withInitializer(new ConfigDataApplicationContextInitializer())
          .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
          .withUserConfiguration(SecurityProperties.class);

  @Test
  void localProfileBindsEverySessionPolicy() {
    runner
        .withPropertyValues("spring.profiles.active=local")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              var auth = context.getBean(AuthProperties.class);
              for (var realm : Realm.values()) {
                assertThat(auth.sessionPolicy(realm)).as(realm.name()).isNotNull();
              }
              assertThat(auth.sessionPolicy(Realm.WORKFORCE).idleTimeout())
                  .isEqualTo(Duration.ofMinutes(30));
              assertThat(auth.sessionPolicy(Realm.CONSUMER).idleTimeout())
                  .isEqualTo(Duration.ofDays(30));
              assertThat(context.getBean(CorsProperties.class).allowedOrigins())
                  .containsExactly("http://localhost:3000", "http://localhost:4200");
            });
  }

  @Test
  void withoutSecretsTheApplicationRefusesToStart() {
    runner
        .withPropertyValues("spring.profiles.active=prod")
        .run(
            context ->
                assertThat(context)
                    .hasFailed()
                    .getFailure()
                    .rootCause()
                    .hasMessageContaining("healthram"));
  }

  @Test
  void wildcardCorsOriginIsRejected() {
    runner
        .withPropertyValues(
            "spring.profiles.active=local", "healthram.cors.allowed-origins=https://*.example.com")
        .run(context -> assertThat(context).hasFailed());
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties({
    AuthProperties.class,
    JwtProperties.class,
    CorsProperties.class,
    SecurityHeadersProperties.class
  })
  static class SecurityProperties {}
}
