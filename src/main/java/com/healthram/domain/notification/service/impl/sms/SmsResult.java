/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

/**
 * What a gateway did with one message. A gateway that cannot work at all (unreachable, wrong key,
 * no balance) throws {@link SmsGatewayException} instead, which counts against the circuit breaker.
 */
public sealed interface SmsResult {

  /**
   * The gateway accepted the message for delivery.
   *
   * @param providerMessageId the gateway's id, for tracing a delivery with the vendor
   */
  record Accepted(String providerMessageId) implements SmsResult {}

  /**
   * The gateway refused this recipient: an invalid number, a number on a do-not-disturb list. The
   * gateway itself is fine.
   *
   * @param code the gateway's error code
   * @param reason the gateway's explanation, without personal data
   */
  record Rejected(String code, String reason) implements SmsResult {}
}
