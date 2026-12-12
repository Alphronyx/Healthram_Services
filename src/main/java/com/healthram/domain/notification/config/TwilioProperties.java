/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.config;

import java.net.URI;
import java.time.Duration;

import jakarta.validation.constraints.AssertTrue;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Twilio SMS settings, bound from {@code healthram.sms.twilio.*}. Off unless {@code enabled}; when
 * on, every value must be present, or the application does not start.
 *
 * <p>A free Twilio trial account works for development: it sends only to numbers verified in the
 * Twilio console, and prefixes each message with a trial notice.
 *
 * @param enabled whether OTPs are sent through Twilio
 * @param accountSid the account SID, {@code AC} and 32 hex digits
 * @param authToken the auth token; a secret, from the environment only
 * @param fromNumber the Twilio phone number to send from, in E.164 form
 * @param apiBaseUrl the Twilio API address; changed only by tests
 * @param timeout how long to wait for Twilio
 */
@Validated
@ConfigurationProperties(prefix = "healthram.sms.twilio")
public record TwilioProperties(
    boolean enabled,
    String accountSid,
    String authToken,
    String fromNumber,
    @DefaultValue("https://api.twilio.com") URI apiBaseUrl,
    @DefaultValue("5s") Duration timeout) {

  /**
   * Checks that an enabled configuration is complete.
   *
   * @return {@code true} if disabled or complete
   */
  @AssertTrue(
      message =
          "Twilio needs TWILIO_ACCOUNT_SID (AC...), TWILIO_AUTH_TOKEN and TWILIO_FROM_NUMBER"
              + " (+E.164) when enabled")
  public boolean isComplete() {
    return !enabled
        || (accountSid != null
            && accountSid.matches("AC[0-9a-fA-F]{32}")
            && authToken != null
            && !authToken.isBlank()
            && fromNumber != null
            && fromNumber.matches("\\+[1-9][0-9]{6,14}"));
  }

  /** Returns a description without the auth token. */
  @Override
  public String toString() {
    return "TwilioProperties[enabled=" + enabled + ", accountSid=" + accountSid + "]";
  }
}
