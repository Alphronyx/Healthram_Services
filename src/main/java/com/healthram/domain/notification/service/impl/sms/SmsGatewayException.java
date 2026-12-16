/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

/**
 * The gateway cannot send at all: unreachable, timed out, a wrong key, no balance, a template not
 * registered. Counts against the circuit breaker. The message must never contain an OTP or a full
 * phone number.
 */
public class SmsGatewayException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message what went wrong, without personal data
   */
  public SmsGatewayException(String message) {
    super(message);
  }

  /**
   * Creates the exception with its cause.
   *
   * @param message what went wrong, without personal data
   * @param cause the cause
   */
  public SmsGatewayException(String message, Throwable cause) {
    super(message, cause);
  }
}
