/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.config;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Twilio SMS settings, bound from {@code healthram.sms.twilio.*}; used when {@code
 * healthram.sms.provider=twilio}. Checked when the gateway starts.
 *
 * <p>A free Twilio trial account works for development: it sends only to numbers verified in the
 * Twilio console, and prefixes each message with a trial notice.
 *
 * @param accountSid the account SID, {@code AC} and 32 hex digits
 * @param authToken the auth token; a secret, from the environment only
 * @param fromNumber the Twilio phone number to send from, in E.164 form
 * @param apiBaseUrl the Twilio API address; changed only by tests
 * @param timeout how long to wait for Twilio
 */
@ConfigurationProperties(prefix = "healthram.sms.twilio")
public record TwilioProperties(
    String accountSid,
    String authToken,
    String fromNumber,
    @DefaultValue("https://api.twilio.com") URI apiBaseUrl,
    @DefaultValue("5s") Duration timeout) {

  /**
   * Checks that the settings are enough to send.
   *
   * @throws IllegalStateException naming what is missing
   */
  public void requireComplete() {
    var complete =
        accountSid != null
            && accountSid.matches("AC[0-9a-fA-F]{32}")
            && authToken != null
            && !authToken.isBlank()
            && fromNumber != null
            && fromNumber.matches("\\+[1-9][0-9]{6,14}");
    if (!complete) {
      throw new IllegalStateException(
          "Twilio needs TWILIO_ACCOUNT_SID (AC...), TWILIO_AUTH_TOKEN and TWILIO_FROM_NUMBER"
              + " (+E.164)");
    }
  }

  /** Returns a description without the auth token. */
  @Override
  public String toString() {
    return "TwilioProperties[accountSid=" + accountSid + "]";
  }
}
