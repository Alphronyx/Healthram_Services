/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service;

import com.healthram.common.exception.HealthRamException;

/**
 * Sends SMS messages. This is the notification domain's public API for SMS.
 *
 * <p>Indian telecom rules (TRAI DLT) require every commercial SMS to use a pre-registered template,
 * so this interface exposes one method per template rather than free text.
 *
 * <p>The vendor is chosen by {@code healthram.sms.provider} ({@code SMS_PROVIDER}): {@code
 * fast2sms}, {@code twilio}, or {@code log} (local and test only; writes the message to the log).
 * Outside local and test, the application does not start without a real gateway.
 */
public interface SmsService {

  /**
   * Sends a one-time password.
   *
   * @param mobileE164 recipient in E.164 form, for example {@code +919876543210}
   * @param languageCode {@code en}, {@code hi} or {@code or}; English for any other or {@code null}
   * @param otp the one-time password
   * @param validityMinutes how long the OTP is valid, shown in the message
   * @throws HealthRamException with {@code SERVICE_UNAVAILABLE} if the gateway cannot accept it
   */
  void sendOtp(String mobileE164, String languageCode, String otp, long validityMinutes);

  /**
   * Tells a patient that delivery has started in their PIN code (screen 1.9, "Notify me by SMS").
   *
   * @param mobileE164 recipient in E.164 form
   * @param languageCode {@code en}, {@code hi} or {@code or}; English for any other
   * @param pincode the PIN code now served
   * @throws HealthRamException with {@code SERVICE_UNAVAILABLE} if the gateway cannot accept it
   */
  void sendDeliveryAvailable(String mobileE164, String languageCode, String pincode);
}
