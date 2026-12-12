/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service;

import com.healthram.common.exception.HealthRamException;

/**
 * Sends SMS messages. This is the notification domain's public API for SMS.
 *
 * <p>Indian telecom rules (TRAI DLT) require every commercial SMS to use a pre-registered template,
 * so this interface exposes one method per template rather than free text.
 *
 * <p>Production needs an implementation backed by a DLT-registered SMS gateway. Until one exists,
 * the application refuses to start outside the {@code local} and {@code test} profiles, which use
 * {@link com.healthram.domain.notification.service.impl.LoggingSmsService}.
 */
public interface SmsService {

  /**
   * Sends a one-time password.
   *
   * @param mobileE164 recipient in E.164 form, for example {@code +919876543210}
   * @param otp the one-time password
   * @param validityMinutes how long the OTP is valid, shown in the message
   * @throws HealthRamException with {@code SERVICE_UNAVAILABLE} if the gateway cannot accept it
   */
  void sendOtp(String mobileE164, String otp, long validityMinutes);
}
