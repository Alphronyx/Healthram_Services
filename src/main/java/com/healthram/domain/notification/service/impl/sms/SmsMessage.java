/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

import java.util.List;
import java.util.Objects;

import com.healthram.common.util.PhoneNumbers;

/**
 * One SMS to send, in both forms a gateway may need: the full text, for gateways that send text,
 * and the template with its variables, for DLT gateways that send a registered template id.
 *
 * @param to the recipient in E.164 form, for example {@code +919876543210}
 * @param template which message
 * @param languageCode the language of {@code text}
 * @param variables the values of the template's variables, in order
 * @param text the full text
 */
public record SmsMessage(
    String to, SmsTemplate template, String languageCode, List<String> variables, String text) {

  /** Checks the arguments and makes the variables immutable. */
  public SmsMessage {
    Objects.requireNonNull(to, "to");
    Objects.requireNonNull(template, "template");
    Objects.requireNonNull(languageCode, "languageCode");
    Objects.requireNonNull(text, "text");
    variables = List.copyOf(variables);
  }

  /** Returns a description without the text or variables, which may hold an OTP. */
  @Override
  public String toString() {
    return "SmsMessage[to=" + PhoneNumbers.mask(to) + ", template=" + template + "]";
  }
}
