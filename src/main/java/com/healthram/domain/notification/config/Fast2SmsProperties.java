/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.config;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Fast2SMS settings, bound from {@code healthram.sms.fast2sms.*}; used when {@code
 * healthram.sms.provider=fast2sms}. Checked when the gateway starts, so a missing value stops the
 * application instead of failing the first OTP.
 *
 * @param apiKey the API authorization key (Fast2SMS: Settings, API Key); a secret, from the
 *     environment only
 * @param route {@code QUICK} sends the text, without DLT registration, at a higher price; {@code
 *     DLT} sends registered templates and is the one for production
 * @param senderId the DLT-approved sender id (header), 3 to 6 letters; for {@code DLT}
 * @param dltTemplates the Fast2SMS message id of each DLT template, keyed {@code otp}, {@code
 *     delivery-available-en}, {@code delivery-available-hi}, {@code delivery-available-or}; a key
 *     without a language serves every language; for {@code DLT}
 * @param apiBaseUrl the Fast2SMS address; changed only by tests
 * @param timeout how long to wait for Fast2SMS
 */
@ConfigurationProperties(prefix = "healthram.sms.fast2sms")
public record Fast2SmsProperties(
    String apiKey,
    @DefaultValue("quick") Route route,
    String senderId,
    Map<String, String> dltTemplates,
    @DefaultValue("https://www.fast2sms.com") URI apiBaseUrl,
    @DefaultValue("5s") Duration timeout) {

  private static final Pattern SENDER_ID = Pattern.compile("[A-Za-z]{3,6}");

  /** The DLT templates that must exist before the gateway starts on the DLT route. */
  private static final String[] REQUIRED_TEMPLATES = {"otp", "delivery-available-en"};

  /** Which Fast2SMS route sends the messages. */
  public enum Route {
    /** Quick SMS: the full text, no DLT registration, priced per SMS. */
    QUICK,
    /** DLT SMS: a registered template id with its variables, from a registered sender id. */
    DLT
  }

  /** Drops blank template ids, as left by unset environment variables. */
  public Fast2SmsProperties {
    dltTemplates =
        dltTemplates == null
            ? Map.of()
            : dltTemplates.entrySet().stream()
                .filter(e -> e.getValue() != null && !e.getValue().isBlank())
                .collect(
                    java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, e -> e.getValue().strip()));
  }

  /**
   * Checks that the settings are enough to send.
   *
   * @throws IllegalStateException naming what is missing
   */
  public void requireComplete() {
    if (apiKey == null || apiKey.isBlank()) {
      throw new IllegalStateException(
          "Fast2SMS needs FAST2SMS_API_KEY, and this process does not see it. If you set it"
              + " with SetEnvironmentVariable, close and reopen the IDE (not just the window), or"
              + " add it to the run configuration's environment variables.");
    }
    if (route == Route.DLT) {
      if (senderId == null || !SENDER_ID.matcher(senderId).matches()) {
        throw new IllegalStateException(
            "Fast2SMS DLT route needs FAST2SMS_SENDER_ID: the approved header, 3 to 6 letters");
      }
      for (var key : REQUIRED_TEMPLATES) {
        if (!dltTemplates.containsKey(key)) {
          throw new IllegalStateException(
              "Fast2SMS DLT route needs the message id of template '" + key + "'");
        }
      }
    }
  }

  /**
   * Returns the DLT message id for a template in a language: the language's own, else the one
   * without a language, else English.
   *
   * @param key the template key, for example {@code delivery-available}
   * @param languageCode the language
   * @return the message id, if registered
   */
  public Optional<String> dltTemplateId(String key, String languageCode) {
    return Optional.ofNullable(dltTemplates.get(key + "-" + languageCode))
        .or(() -> Optional.ofNullable(dltTemplates.get(key)))
        .or(() -> Optional.ofNullable(dltTemplates.get(key + "-en")));
  }

  /** Returns a description without the API key. */
  @Override
  public String toString() {
    return "Fast2SmsProperties[route=" + route + ", senderId=" + senderId + "]";
  }
}
