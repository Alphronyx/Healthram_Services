/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service;

/** Notification dispatch abstraction. Implementations send SMS, WhatsApp, and push. */
public interface NotificationService {

  /** Sends an OTP via SMS to the given mobile number. */
  void sendOtp(String mobileNumber, String otp);

  /** Sends a plain text SMS. */
  void sendSms(String mobileNumber, String message);

  /** Sends a WhatsApp message. */
  void sendWhatsApp(String mobileNumber, String message);
}
