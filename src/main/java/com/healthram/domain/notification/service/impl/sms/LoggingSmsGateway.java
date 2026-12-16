/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.healthram.common.util.PhoneNumbers;

import lombok.extern.slf4j.Slf4j;

/**
 * Development-only {@link SmsGateway} that writes the message, OTP included, to the log instead of
 * sending it. Active when {@code healthram.sms.provider=log} (the default), and only in the {@code
 * local} and {@code test} profiles: logging an OTP anywhere else would let anyone with log access
 * sign in as the patient. In any other profile there is then no gateway, and the application does
 * not start.
 */
@Slf4j
@Component
@Profile({"local", "test"})
@ConditionalOnProperty(
    prefix = "healthram.sms",
    name = "provider",
    havingValue = "log",
    matchIfMissing = true)
public class LoggingSmsGateway implements SmsGateway {

  /** {@inheritDoc} */
  @Override
  public String name() {
    return "log";
  }

  /** {@inheritDoc} Logs at WARN, so it stands out in the local console. */
  @Override
  public SmsResult send(SmsMessage message) {
    log.warn(
        "[LOCAL ONLY – SMS NOT SENT] to {}: {}", PhoneNumbers.mask(message.to()), message.text());
    return new SmsResult.Accepted("log");
  }
}
