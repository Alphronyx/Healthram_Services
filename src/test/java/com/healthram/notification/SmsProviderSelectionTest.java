/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import com.healthram.domain.notification.config.Fast2SmsProperties;
import com.healthram.domain.notification.config.OtpAutofillProperties;
import com.healthram.domain.notification.config.TwilioProperties;
import com.healthram.domain.notification.service.SmsService;
import com.healthram.domain.notification.service.impl.GatewaySmsService;
import com.healthram.domain.notification.service.impl.sms.Fast2SmsGateway;
import com.healthram.domain.notification.service.impl.sms.LoggingSmsGateway;
import com.healthram.domain.notification.service.impl.sms.SmsGateway;
import com.healthram.domain.notification.service.impl.sms.TwilioSmsGateway;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * Loads the real {@code application*.yml} and checks that {@code SMS_PROVIDER} picks exactly one
 * gateway, and that a wrong setup stops the start instead of failing the first OTP.
 */
class SmsProviderSelectionTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withInitializer(new ConfigDataApplicationContextInitializer())
          .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
          .withUserConfiguration(Sms.class);

  @Test
  @DisplayName("local without SMS_PROVIDER logs the OTP")
  void localDefault() {
    runner
        .withPropertyValues("spring.profiles.active=local")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context.getBean(SmsGateway.class)).isInstanceOf(LoggingSmsGateway.class);
            });
  }

  @Test
  @DisplayName("fast2sms with a key: the Fast2SMS gateway on the Quick route")
  void fast2sms() {
    runner
        .withPropertyValues(
            "spring.profiles.active=local",
            "healthram.sms.provider=fast2sms",
            "healthram.sms.fast2sms.api-key=test-key")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context).getBeans(SmsGateway.class).hasSize(1);
              assertThat(context.getBean(SmsGateway.class)).isInstanceOf(Fast2SmsGateway.class);
              assertThat(context.getBean(Fast2SmsProperties.class).route())
                  .isEqualTo(Fast2SmsProperties.Route.QUICK);
            });
  }

  @Test
  @DisplayName("fast2sms DLT: sender id and template ids bind from the environment names")
  void fast2smsDlt() {
    runner
        .withPropertyValues(
            "spring.profiles.active=local",
            "SMS_PROVIDER=fast2sms",
            "FAST2SMS_API_KEY=test-key",
            "FAST2SMS_ROUTE=dlt",
            "FAST2SMS_SENDER_ID=HLTRAM",
            "FAST2SMS_DLT_OTP=171001",
            "FAST2SMS_DLT_DELIVERY_AVAILABLE_EN=171002")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              var properties = context.getBean(Fast2SmsProperties.class);
              assertThat(properties.dltTemplateId("otp", "en")).hasValue("171001");
              assertThat(properties.dltTemplateId("delivery-available", "hi")).hasValue("171002");
            });
  }

  @Test
  @DisplayName("fast2sms without a key does not start")
  void fast2smsWithoutKey() {
    runner
        .withPropertyValues(
            "spring.profiles.active=local",
            "healthram.sms.provider=fast2sms",
            // Cleared here, so a FAST2SMS_API_KEY in the developer's environment cannot leak in.
            "healthram.sms.fast2sms.api-key=")
        .run(
            context ->
                assertThat(context)
                    .hasFailed()
                    .getFailure()
                    .rootCause()
                    .hasMessageContaining("FAST2SMS_API_KEY"));
  }

  @Test
  @DisplayName("outside local and test, 'log' gives no gateway and the application does not start")
  void logOutsideLocal() {
    runner
        .withPropertyValues("healthram.sms.provider=log")
        .run(
            context ->
                assertThat(context)
                    .hasFailed()
                    .getFailure()
                    .rootCause()
                    .hasMessageContaining("SMS_PROVIDER"));
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties({
    Fast2SmsProperties.class,
    TwilioProperties.class,
    OtpAutofillProperties.class
  })
  @Import({
    Fast2SmsGateway.class,
    TwilioSmsGateway.class,
    LoggingSmsGateway.class,
    GatewaySmsService.class
  })
  static class Sms {

    @Bean
    CircuitBreakerRegistry circuitBreakerRegistry() {
      return CircuitBreakerRegistry.ofDefaults();
    }

    @Bean
    MeterRegistry meterRegistry() {
      return new SimpleMeterRegistry();
    }

    /** Makes the service a dependency, so the context builds it at start. */
    @Bean
    Object smsUser(SmsService sms) {
      return sms;
    }
  }
}
