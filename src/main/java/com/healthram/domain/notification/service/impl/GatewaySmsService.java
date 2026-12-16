/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.notification.config.OtpAutofillProperties;
import com.healthram.domain.notification.service.SmsService;
import com.healthram.domain.notification.service.impl.sms.SmsGateway;
import com.healthram.domain.notification.service.impl.sms.SmsGatewayException;
import com.healthram.domain.notification.service.impl.sms.SmsMessage;
import com.healthram.domain.notification.service.impl.sms.SmsResult;
import com.healthram.domain.notification.service.impl.sms.SmsTemplate;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

/**
 * The {@link SmsService}: renders each message and hands it to the configured {@link SmsGateway},
 * whichever vendor that is.
 *
 * <ul>
 *   <li><b>Circuit breaker</b> {@code sms-gateway} (settings under {@code resilience4j}): when the
 *       vendor keeps failing, calls fail fast for a while instead of each waiting for a timeout. A
 *       refused recipient does not count; only gateway failures do.
 *   <li><b>No retry</b>: a second OTP SMS after a slow first one confuses the patient; the OTP
 *       service discards an unsent code, and the patient asks again.
 *   <li><b>Metrics</b>: {@code healthram.sms} counted by {@code provider}, {@code template} and
 *       {@code outcome} ({@code accepted}, {@code rejected}, {@code failed}, {@code circuit_open}).
 *   <li><b>Privacy</b>: logs carry the masked number only, never the text or the OTP.
 * </ul>
 *
 * Every failure reaches the caller as {@code SERVICE_UNAVAILABLE}.
 */
@Slf4j
@Service
public class GatewaySmsService implements SmsService {

  static final String CIRCUIT_BREAKER = "sms-gateway";
  static final String METRIC = "healthram.sms";

  private final SmsGateway gateway;
  private final CircuitBreaker circuitBreaker;
  private final MeterRegistry meters;
  private final OtpAutofillProperties autofill;

  /**
   * Creates the service; stops the application if no gateway is configured.
   *
   * @param gateways the gateway chosen by {@code healthram.sms.provider}
   * @param circuitBreakers the circuit breakers
   * @param meters the metrics registry
   * @param autofill the lines that let phones fill the OTP in by themselves
   */
  public GatewaySmsService(
      ObjectProvider<SmsGateway> gateways,
      CircuitBreakerRegistry circuitBreakers,
      MeterRegistry meters,
      OtpAutofillProperties autofill) {
    this.gateway =
        gateways.getIfAvailable(
            () -> {
              throw new IllegalStateException(
                  "No SMS gateway: set SMS_PROVIDER (healthram.sms.provider) to fast2sms or"
                      + " twilio. 'log' works only in the local and test profiles.");
            });
    this.circuitBreaker = circuitBreakers.circuitBreaker(CIRCUIT_BREAKER);
    this.meters = meters;
    this.autofill = autofill;
    log.info("SMS gateway: {}", gateway.name());
  }

  /** {@inheritDoc} */
  @Override
  public void sendOtp(String mobileE164, String languageCode, String otp, long validityMinutes) {
    var language = SmsTemplates.otpLanguage(languageCode);
    send(
        new SmsMessage(
            mobileE164,
            SmsTemplate.OTP,
            language,
            // DLT: the registered template holds the auto-fill lines; the code is its third
            // variable when the "@domain #code" line is used.
            autofill.hasWebDomain()
                ? List.of(otp, String.valueOf(validityMinutes), otp)
                : List.of(otp, String.valueOf(validityMinutes)),
            SmsTemplates.otp(language, otp, validityMinutes) + autofill.suffix(otp)));
  }

  /** {@inheritDoc} */
  @Override
  public void sendDeliveryAvailable(String mobileE164, String languageCode, String pincode) {
    var language = SmsTemplates.deliveryAvailableLanguage(languageCode);
    send(
        new SmsMessage(
            mobileE164,
            SmsTemplate.DELIVERY_AVAILABLE,
            language,
            List.of(pincode),
            SmsTemplates.deliveryAvailable(language, pincode)));
  }

  private void send(SmsMessage message) {
    var to = PhoneNumbers.mask(message.to());
    SmsResult result;
    try {
      result = circuitBreaker.executeSupplier(() -> gateway.send(message));
    } catch (CallNotPermittedException e) {
      count(message, "circuit_open");
      log.error("{} SMS to {} not sent: {} circuit open", message.template(), to, gateway.name());
      throw unavailable("SMS gateway circuit open");
    } catch (SmsGatewayException e) {
      count(message, "failed");
      log.error("{} SMS to {} failed: {}", message.template(), to, e.getMessage());
      throw unavailable(gateway.name() + " failed");
    }
    switch (result) {
      case SmsResult.Accepted accepted -> {
        count(message, "accepted");
        log.info(
            "{} SMS to {} accepted by {} (id {})",
            message.template(),
            to,
            gateway.name(),
            accepted.providerMessageId());
      }
      case SmsResult.Rejected rejected -> {
        count(message, "rejected");
        log.warn(
            "{} SMS to {} refused by {}: {} {}",
            message.template(),
            to,
            gateway.name(),
            rejected.code(),
            rejected.reason());
        throw unavailable(gateway.name() + " refused the recipient");
      }
    }
  }

  private void count(SmsMessage message, String outcome) {
    Counter.builder(METRIC)
        .description("SMS handed to the gateway, by outcome")
        .tag("provider", gateway.name())
        .tag("template", message.template().key())
        .tag("outcome", outcome)
        .register(meters)
        .increment();
  }

  private static HealthRamException unavailable(String detail) {
    return new HealthRamException(ErrorCode.SERVICE_UNAVAILABLE, detail);
  }
}
