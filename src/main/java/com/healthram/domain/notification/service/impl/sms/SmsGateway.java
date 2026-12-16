/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

/**
 * One SMS vendor. Exactly one implementation is active, chosen by {@code healthram.sms.provider}
 * ({@code SMS_PROVIDER}). Adding a vendor is one new class with {@code @ConditionalOnProperty} on
 * that setting, plus its own settings record; nothing else changes.
 *
 * <p>Implementations never log an OTP or a full phone number, and never retry on their own: a
 * repeated OTP SMS confuses the patient, who can ask for a new code instead.
 */
public interface SmsGateway {

  /**
   * Returns the vendor's name, as set in {@code healthram.sms.provider}; used in logs and metrics.
   *
   * @return for example {@code fast2sms}
   */
  String name();

  /**
   * Sends one message.
   *
   * @param message the message
   * @return accepted, or rejected for this recipient
   * @throws SmsGatewayException if the gateway cannot send at all
   */
  SmsResult send(SmsMessage message);
}
