/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import java.util.Map;

/**
 * The text of each SMS, per language. In India each text must match a template registered on the
 * DLT platform before it is sent in production: change a text here only together with its
 * registration. Hindi and Odia texts are sent as Unicode SMS (70 characters per part instead of
 * 160), so keep them short.
 */
final class SmsTemplates {

  private static final String ENGLISH = "en";

  /**
   * The OTP text. The code comes first, so that it is visible in the notification and found by
   * auto-fill. DLT registration: {@code {#var#} is your HealthRam sign-in code. It is valid for
   * {#var#} minutes. Do not share it with anyone.} and its Hindi and Odia versions.
   */
  private static final Map<String, String> OTP =
      Map.of(
          "en",
          "%s is your HealthRam sign-in code. It is valid for %d minutes. Do not share it with"
              + " anyone.",
          "hi",
          "%s आपका HealthRam साइन-इन कोड है। यह %d मिनट तक मान्य है। इसे किसी को न बताएं।",
          "or",
          "%s ଆପଣଙ୍କ HealthRam ସାଇନ୍-ଇନ୍ କୋଡ୍। ଏହା %d ମିନିଟ୍ ପାଇଁ ବୈଧ। ଏହା କାହାକୁ କୁହନ୍ତୁ ନାହିଁ।");

  private static final Map<String, String> DELIVERY_AVAILABLE =
      Map.of(
          "en",
          "HealthRam: we now deliver to PIN code %s. Open the HealthRam app to upload your"
              + " prescription.",
          "hi",
          "HealthRam: अब हम पिन कोड %s पर डिलीवरी करते हैं। अपना पर्चा अपलोड करने के लिए HealthRam"
              + " ऐप खोलें।",
          "or",
          "HealthRam: ଆମେ ବର୍ତ୍ତମାନ ପିନ୍ କୋଡ୍ %s ରେ ଡେଲିଭରି କରୁଛୁ। ଆପଣଙ୍କ ପ୍ରେସକ୍ରିପସନ୍ ଅପଲୋଡ୍ କରିବାକୁ"
              + " HealthRam ଆପ୍ ଖୋଲନ୍ତୁ।");

  private SmsTemplates() {}

  /**
   * Returns the language the OTP is sent in: the requested one when there is a text in it,
   * otherwise English.
   *
   * @param languageCode the requested language, or {@code null}
   * @return {@code en}, {@code hi} or {@code or}
   */
  static String otpLanguage(String languageCode) {
    return supported(OTP, languageCode);
  }

  /**
   * Returns the OTP text.
   *
   * @param languageCode a language from {@link #otpLanguage}
   * @param otp the code
   * @param validityMinutes how long it is valid
   * @return the message
   */
  static String otp(String languageCode, String otp, long validityMinutes) {
    return OTP.get(otpLanguage(languageCode)).formatted(otp, validityMinutes);
  }

  /**
   * Returns the "delivery has started" text.
   *
   * @param languageCode the language; English when there is no text in it
   * @param pincode the PIN code now served
   * @return the message
   */
  static String deliveryAvailable(String languageCode, String pincode) {
    return DELIVERY_AVAILABLE.get(deliveryAvailableLanguage(languageCode)).formatted(pincode);
  }

  /**
   * Returns the language the "delivery has started" text is sent in: the patient's when there is a
   * text in it, otherwise English.
   *
   * @param languageCode the patient's language
   * @return {@code en}, {@code hi} or {@code or}
   */
  static String deliveryAvailableLanguage(String languageCode) {
    return supported(DELIVERY_AVAILABLE, languageCode);
  }

  private static String supported(Map<String, String> texts, String languageCode) {
    return languageCode != null && texts.containsKey(languageCode) ? languageCode : ENGLISH;
  }
}
