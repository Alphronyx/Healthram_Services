/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.config;

import jakarta.validation.constraints.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Lines added to the OTP SMS so that phones fill the code in by themselves (screen 1.3, "Code
 * filled in automatically from your SMS"). Bound from {@code healthram.sms.otp-autofill.*}. Both
 * are optional; without them Android shows a one-tap "Allow" prompt (SMS User Consent API) and iOS
 * suggests the code above the keyboard.
 *
 * <ul>
 *   <li>{@code androidAppHash}: the 11-character hash of the Android app's package and signing key,
 *       for the SMS Retriever API, which fills the code in with no tap at all.
 *   <li>{@code webDomain}: adds the origin-bound line {@code @domain #code} as the last line, read
 *       by iOS and by browsers (WebOTP), so that the code is offered only on the HealthRam website
 *       and app and not on a phishing site.
 * </ul>
 *
 * <p>With the Fast2SMS DLT route, the registered OTP template must contain these lines as fixed
 * text, the code being its third {@code {#var#}}: see docs/backend-design/otp-verification.md.
 *
 * @param androidAppHash the SMS Retriever app hash, or empty
 * @param webDomain the website's host name, for example {@code app.healthram.in}, or empty
 */
@Validated
@ConfigurationProperties(prefix = "healthram.sms.otp-autofill")
public record OtpAutofillProperties(
    @Pattern(regexp = "|[A-Za-z0-9+/]{11}", message = "must be the 11-character app hash")
        String androidAppHash,
    @Pattern(
            regexp = "|[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+",
            message = "must be a host name such as app.healthram.in")
        String webDomain) {

  /** Treats missing values as empty. */
  public OtpAutofillProperties {
    androidAppHash = androidAppHash == null ? "" : androidAppHash.strip();
    webDomain = webDomain == null ? "" : webDomain.strip();
  }

  /**
   * Reports whether the origin-bound line is added.
   *
   * @return {@code true} if a web domain is set
   */
  public boolean hasWebDomain() {
    return !webDomain.isEmpty();
  }

  /**
   * Returns the lines to add after the OTP text, starting with a blank line, or an empty string.
   *
   * @param otp the code
   * @return the lines
   */
  public String suffix(String otp) {
    var out = new StringBuilder();
    if (!androidAppHash.isEmpty()) {
      out.append('\n').append(androidAppHash);
    }
    if (hasWebDomain()) {
      // Must be the last line: "@domain #code".
      out.append('\n').append('@').append(webDomain).append(" #").append(otp);
    }
    return out.isEmpty() ? "" : "\n" + out;
  }
}
