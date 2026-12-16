/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.language;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.healthram.common.exception.ErrorCode;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Screen 1.1 (choose language) and 5.2 (language and display), BR-ENR-001 and BR-PAT-001: the list
 * of languages, the language of the OTP SMS, keeping the account and the patient's own profile in
 * the same language, and server messages in Hindi and Odia.
 */
class LanguageChoiceTest extends SecurityIntegrationTest {

  private static final String SUNITA = "9437000001"; // saved language: Odia
  private static final String RAJESH = "9437000002"; // English; full care of his father
  private static final String SUBHASHREE = "9437000004"; // English; one open waitlist request
  private static final String NEW_NUMBER = "9876543210";

  private static final String SUNITA_ACCOUNT = "c0000000-0000-4000-8000-000000000001";
  private static final String RAJESH_ACCOUNT = "c0000000-0000-4000-8000-000000000002";
  private static final String SUBHASHREE_ACCOUNT = "c0000000-0000-4000-8000-000000000004";
  private static final String SUNITA_PATIENT = "b0000000-0000-4000-8000-000000000001";
  private static final String RAJESH_FATHER = "b0000000-0000-4000-8000-000000000003";
  private static final String SUBHASHREE_PATIENT = "b0000000-0000-4000-8000-000000000006";

  // ── Screen 1.1: the list ────────────────────────────────────────────────

  @Test
  @DisplayName("languages are listed in their set order, English first, whatever their names")
  void displayOrder() throws Exception {
    jdbc.sql(
            "insert into ref.language (code, name_en, name_native, display_order)"
                + " values ('bn', 'Bengali', 'বাংলা', 4)")
        .update();
    jdbc.sql(
            "insert into ref.language (code, name_en, name_native, is_active, display_order)"
                + " values ('ta', 'Tamil', 'தமிழ்', false, 5)")
        .update();

    expectOk(perform(MockMvcRequestBuilders.get("/v1/languages")))
        .andExpect(
            jsonPath("$[*].code").value(org.hamcrest.Matchers.contains("en", "hi", "or", "bn")))
        .andExpect(jsonPath("$[1].nativeName").value("हिन्दी"));
  }

  @Test
  @DisplayName("two languages cannot share a place in the list")
  void displayOrderIsUnique() {
    var thrown =
        org.assertj.core.api.Assertions.catchThrowable(
            () ->
                jdbc.sql(
                        "insert into ref.language (code, name_en, name_native, display_order)"
                            + " values ('bn', 'Bengali', 'বাংলা', 2)")
                    .update());
    assertThat(thrown).isNotNull();
  }

  // ── Screen 1.2: the OTP SMS ─────────────────────────────────────────────

  @Test
  @DisplayName("the OTP SMS is in the language chosen on 1.1; else the saved one; else English")
  void otpLanguage() throws Exception {
    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", NEW_NUMBER, "language", "or")));
    assertThat(sms.lastOtpLanguage("+91" + NEW_NUMBER)).isEqualTo("or");

    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", SUNITA)));
    assertThat(sms.lastOtpLanguage("+91" + SUNITA)).isEqualTo("or");

    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", RAJESH, "language", "hi")));
    assertThat(sms.lastOtpLanguage("+91" + RAJESH)).isEqualTo("hi");

    // A language that is not offered: the saved one, or English for a new number.
    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", SUBHASHREE, "language", "ta")));
    assertThat(sms.lastOtpLanguage("+91" + SUBHASHREE)).isEqualTo("en");
    clearOtpCooldowns();
    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", NEW_NUMBER)));
    assertThat(sms.lastOtpLanguage("+91" + NEW_NUMBER)).isEqualTo("en");
  }

  @Test
  @DisplayName("a language that is not a two-letter code is refused")
  void otpLanguageFormat() throws Exception {
    post("/v1/auth/otp", Map.of("mobileNumber", NEW_NUMBER, "language", "odia"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
  }

  // ── Screen 1.3: saving the choice ───────────────────────────────────────

  @Test
  @DisplayName("a new account is created in the chosen language")
  void newAccount() throws Exception {
    verify(NEW_NUMBER, "hi");

    assertThat(accountLanguage("+91" + NEW_NUMBER)).isEqualTo("hi");
  }

  @Test
  @DisplayName("a returning patient who picks another language switches, with their own profile")
  void returningPatientSwitches() throws Exception {
    verify(SUNITA, "hi");

    assertThat(accountLanguageById(SUNITA_ACCOUNT)).isEqualTo("hi");
    assertThat(patientLanguage(SUNITA_PATIENT)).isEqualTo("hi");
    // Rajesh manages Sunita's record too, but his own account keeps its language.
    assertThat(accountLanguageById(RAJESH_ACCOUNT)).isEqualTo("en");
  }

  @Test
  @DisplayName("without a language (1.1 not shown), the saved language stays")
  void noLanguageKeepsSaved() throws Exception {
    verify(SUNITA, null);

    assertThat(accountLanguageById(SUNITA_ACCOUNT)).isEqualTo("or");
    assertThat(patientLanguage(SUNITA_PATIENT)).isEqualTo("or");
  }

  @Test
  @DisplayName("a switch at sign-in moves SMS still waiting to be sent to the new language")
  void switchMovesWaitlist() throws Exception {
    verify(SUBHASHREE, "or");

    assertThat(waitlistLanguages(SUBHASHREE_ACCOUNT)).containsOnly("or");
    assertThat(patientLanguage(SUBHASHREE_PATIENT)).isEqualTo("or");
  }

  // ── Screen 5.2: changing it later in Account ────────────────────────────

  @Test
  @DisplayName("changing the own profile's language changes the app and SMS language too")
  void ownProfileChange() throws Exception {
    var token = signInConsumer(SUBHASHREE).get("accessToken").asText();

    expectOk(
        patch(
            "/v1/patients/" + SUBHASHREE_PATIENT + "/profile",
            token,
            Map.of("languageCode", "hi")));

    assertThat(accountLanguageById(SUBHASHREE_ACCOUNT)).isEqualTo("hi");
    assertThat(waitlistLanguages(SUBHASHREE_ACCOUNT)).containsOnly("hi");
    expectOk(getAs("/v1/me", token)).andExpect(jsonPath("$.languageCode").value("hi"));
  }

  @Test
  @DisplayName("changing a family member's language leaves the account holder's alone")
  void familyMemberChange() throws Exception {
    var token = signInConsumer(RAJESH).get("accessToken").asText();

    expectOk(
        patch("/v1/patients/" + RAJESH_FATHER + "/profile", token, Map.of("languageCode", "hi")));

    assertThat(patientLanguage(RAJESH_FATHER)).isEqualTo("hi");
    assertThat(accountLanguageById(RAJESH_ACCOUNT)).isEqualTo("en");
  }

  @Test
  @DisplayName("a language that is not offered keeps the current one")
  void unknownLanguageOnProfile() throws Exception {
    var token = signInConsumer(SUBHASHREE).get("accessToken").asText();

    expectOk(
        patch(
            "/v1/patients/" + SUBHASHREE_PATIENT + "/profile",
            token,
            Map.of("languageCode", "ta")));

    assertThat(accountLanguageById(SUBHASHREE_ACCOUNT)).isEqualTo("en");
    assertThat(patientLanguage(SUBHASHREE_PATIENT)).isEqualTo("en");
  }

  // ── Server messages ─────────────────────────────────────────────────────

  @ParameterizedTest
  @ValueSource(strings = {"hi", "hi-IN", "or", "or-IN", "ta", "en-IN"})
  @DisplayName("error messages follow Accept-Language; English when the language is not offered")
  void errorMessages(String acceptLanguage) throws Exception {
    var expected =
        switch (acceptLanguage.substring(0, 2)) {
          case "hi" -> "आपकी दी गई कुछ जानकारी सही नहीं है।";
          case "or" -> "ଆପଣ ଦେଇଥିବା କିଛି ତଥ୍ୟ ଠିକ୍ ନୁହେଁ।";
          default -> "Some of the information you entered is not valid.";
        };

    perform(
            MockMvcRequestBuilders.post("/v1/auth/otp")
                .header(HttpHeaders.ACCEPT_LANGUAGE, acceptLanguage)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"mobileNumber\":\"123\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith(expected)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"hi", "or"})
  @DisplayName("every message is translated, with the same placeholders as the English one")
  void translationsComplete(String language) throws IOException {
    var english = load("messages/messages.properties");
    var translated = load("messages/messages_" + language + ".properties");

    assertThat(translated.stringPropertyNames())
        .containsExactlyInAnyOrderElementsOf(english.stringPropertyNames());
    for (var key : english.stringPropertyNames()) {
      assertThat(placeholders(translated.getProperty(key)))
          .as("placeholders of %s in %s", key, language)
          .isEqualTo(placeholders(english.getProperty(key)));
    }
    assertThat(english.stringPropertyNames())
        .containsAll(Arrays.stream(ErrorCode.values()).map(c -> "HR." + c.code()).toList());
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private void verify(String mobile, String language) throws Exception {
    var otp = requestOtp(mobile);
    var body = new HashMap<String, Object>();
    body.put("mobileNumber", mobile);
    body.put("otp", otp);
    body.put("device", device("install-" + mobile));
    if (language != null) {
      body.put("language", language);
    }
    expectOk(post("/v1/auth/otp/verify", body));
  }

  private ResultActions patch(String path, String token, Object body) throws Exception {
    return perform(
        MockMvcRequestBuilders.patch(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private String accountLanguage(String mobileE164) {
    return jdbc.sql(
            "select language_code from identity.user_account where mobile_e164 = :m"
                + " and realm = 'consumer'")
        .param("m", mobileE164)
        .query(String.class)
        .single();
  }

  private String accountLanguageById(String accountId) {
    return jdbc.sql("select language_code from identity.user_account where id = :id::uuid")
        .param("id", accountId)
        .query(String.class)
        .single();
  }

  private String patientLanguage(String patientId) {
    return jdbc.sql("select language_code from patient.patient where id = :id::uuid")
        .param("id", patientId)
        .query(String.class)
        .single();
  }

  private java.util.List<String> waitlistLanguages(String accountId) {
    return jdbc.sql(
            "select language_code from patient.delivery_waitlist where account_id = :id::uuid"
                + " and notified_at is null and cancelled_at is null")
        .param("id", accountId)
        .query(String.class)
        .list();
  }

  private static Properties load(String resource) throws IOException {
    var properties = new Properties();
    try (var in = LanguageChoiceTest.class.getClassLoader().getResourceAsStream(resource)) {
      assertThat(in).as(resource).isNotNull();
      properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
    }
    return properties;
  }

  private static int placeholders(String pattern) {
    return new MessageFormat(pattern).getFormatsByArgumentIndex().length;
  }
}
