/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

/**
 * The SMS HealthRam sends. In India each one must match a template registered on the DLT platform;
 * {@link #key()} names its DLT template id in the gateway settings.
 */
public enum SmsTemplate {
  /** A one-time password: variables are the code and its validity in minutes. */
  OTP("otp"),
  /** "We now deliver to your PIN code" (screen 1.9): the variable is the PIN code. */
  DELIVERY_AVAILABLE("delivery-available");

  private final String key;

  SmsTemplate(String key) {
    this.key = key;
  }

  /**
   * Returns the settings key of the template, for example {@code delivery-available}.
   *
   * @return the key
   */
  public String key() {
    return key;
  }
}
