/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import org.springframework.stereotype.Service;

import com.healthram.domain.notification.service.NotificationService;

import lombok.extern.slf4j.Slf4j;

/**
 * Stub notification service – logs the message in local/dev.
 *
 * <p>TODO: Integrate with AWS SNS (SMS), WhatsApp Business API, and FCM (push) for non-local
 * profiles.
 */
@Slf4j
@Service
public class NotificationServiceImpl implements NotificationService {

  @Override
  public void sendOtp(String mobileNumber, String otp) {
    log.info(
        "[NOTIFICATION-STUB] Send OTP {} to ****{}",
        otp,
        mobileNumber.substring(mobileNumber.length() - 4));
    // TODO: integrate with SMS gateway
  }

  @Override
  public void sendSms(String mobileNumber, String message) {
    log.info(
        "[NOTIFICATION-STUB] SMS to ****{}: {}",
        mobileNumber.substring(mobileNumber.length() - 4),
        message);
    // TODO: integrate with SMS gateway
  }

  @Override
  public void sendWhatsApp(String mobileNumber, String message) {
    log.info(
        "[NOTIFICATION-STUB] WhatsApp to ****{}: {}",
        mobileNumber.substring(mobileNumber.length() - 4),
        message);
    // TODO: integrate with WhatsApp Business API
  }
}
