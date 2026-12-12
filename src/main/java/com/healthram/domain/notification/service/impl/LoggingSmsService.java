/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.notification.service.SmsService;

import lombok.extern.slf4j.Slf4j;

/**
 * Development-only {@link SmsService} that writes the OTP to the application log instead of sending
 * an SMS.
 *
 * <p>Active only in the {@code local} and {@code test} profiles. Logging an OTP in any other
 * environment would let anyone with log access sign in as the user. Steps aside when Twilio is
 * enabled ({@link TwilioSmsService}).
 */
@Slf4j
@Service
@Profile({"local", "test"})
@ConditionalOnProperty(
    prefix = "healthram.sms.twilio",
    name = "enabled",
    havingValue = "false",
    matchIfMissing = true)
public class LoggingSmsService implements SmsService {

  /** {@inheritDoc} Logs the OTP at WARN level so it stands out in the local console. */
  @Override
  public void sendOtp(String mobileE164, String otp, long validityMinutes) {
    log.warn(
        "[LOCAL ONLY – SMS NOT SENT] OTP for {} is {} (valid {} min)",
        PhoneNumbers.mask(mobileE164),
        otp,
        validityMinutes);
  }
}
