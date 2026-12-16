/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Consumer sign-in with mobile number and SMS OTP, against the sample personas: Sunita (patient),
 * Rajesh (patient and caregiver), Priya (caregiver only) and new numbers.
 */
class ConsumerSignInTest extends SecurityIntegrationTest {

  private static final String SEND = "/v1/auth/otp";
  private static final String VERIFY = "/v1/auth/otp/verify";

  private static final String SUNITA = "9437000001";
  private static final String RAJESH = "9437000002";
  private static final String PRIYA = "9437000003";
  private static final String NEW_NUMBER = "9876543210";

  /** Locked in the sample data after three wrong codes. */
  private static final String LOCKED_NUMBER = "9999900000";

  @Test
  @DisplayName("a known patient signs in, keeps her account and goes home")
  void knownPatient() {
    var tokens = signInConsumer(SUNITA);

    assertThat(tokens.get("userId").asText()).isEqualTo("c0000000-0000-4000-8000-000000000001");
    assertThat(tokens.get("newAccount").asBoolean()).isFalse();
    assertThat(tokens.get("nextStep").asText()).isEqualTo("HOME");
    assertThat(tokens.get("realm").asText()).isEqualTo("CONSUMER");
    var claims = jwtClaims(tokens.get("accessToken").asText());
    assertThat(claims.get("realm").asText()).isEqualTo("consumer");
    assertThat(claims.get("roles").toString()).contains("patient");
    assertThat(claims.toString()).doesNotContain("9437000001").doesNotContain("Sunita");
    assertThat(auditLines()).anyMatch(l -> l.contains("LOGIN_SUCCEEDED"));
    assertThat(signIns("c0000000-0000-4000-8000-000000000001")).isEqualTo(2); // sample + this one
  }

  @Test
  @DisplayName("a new number creates a consumer account and goes to onboarding")
  void newNumber() {
    var otp = requestOtp(NEW_NUMBER);
    var request = new HashMap<String, Object>();
    request.put("mobileNumber", NEW_NUMBER);
    request.put("otp", otp);
    request.put("language", "or");
    request.put("device", device("new-phone"));
    var tokens = body(expectOk(post(VERIFY, request)));

    assertThat(tokens.get("newAccount").asBoolean()).isTrue();
    assertThat(tokens.get("nextStep").asText()).isEqualTo("ONBOARDING");
    var account =
        jdbc.sql(
                """
                SELECT realm::text, status::text, language_code, display_name
                  FROM identity.user_account WHERE mobile_e164 = ?
                """)
            .param("+91" + NEW_NUMBER)
            .query((rs, n) -> rs.getString(1) + "|" + rs.getString(2) + "|" + rs.getString(3))
            .single();
    assertThat(account).isEqualTo("consumer|active|or");

    clearOtpCooldowns();
    assertThat(signInConsumer(NEW_NUMBER).get("newAccount").asBoolean()).isFalse();
  }

  @Test
  @DisplayName("an unknown language falls back to English")
  void unknownLanguage() {
    var otp = requestOtp(NEW_NUMBER);
    expectOk(post(VERIFY, Map.of("mobileNumber", NEW_NUMBER, "otp", otp, "language", "zz")));
    assertThat(
            jdbc.sql("SELECT language_code FROM identity.user_account WHERE mobile_e164 = ?")
                .param("+91" + NEW_NUMBER)
                .query(String.class)
                .single())
        .isEqualTo("en");
  }

  @Test
  @DisplayName("GET /v1/me lists the patients a caregiver may act for, own record first")
  void meForCaregiver() throws Exception {
    var access = signInConsumer(RAJESH).get("accessToken").asText();

    var me =
        body(
            perform(get("/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk()));

    assertThat(me.get("displayName").asText()).isEqualTo("Rajesh Mohanty");
    assertThat(me.get("signInId").asText()).doesNotContain("9437000002");
    assertThat(me.get("roles").toString()).contains("caregiver").contains("patient");
    var patients = me.get("patients");
    assertThat(patients).hasSize(3);
    assertThat(patients.get(0).get("self").asBoolean()).isTrue();
    var mother = find(patients, "b0000000-0000-4000-8000-000000000001");
    assertThat(mother.get("relationship").asText()).isEqualTo("son");
    assertThat(mother.get("scope").toString()).contains("ORDER").doesNotContain("MANAGE_CONSENT");
  }

  @Test
  @DisplayName("a caregiver without an own record still goes home, with her children listed")
  void caregiverOnly() throws Exception {
    var tokens = signInConsumer(PRIYA);
    assertThat(tokens.get("nextStep").asText()).isEqualTo("HOME");

    var me =
        body(
            perform(
                get("/v1/me")
                    .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + tokens.get("accessToken").asText())));
    assertThat(me.get("patients")).hasSize(2);
    assertThat(me.get("patients").findValuesAsText("self")).doesNotContain("true");
  }

  @Test
  @DisplayName("invalid mobile numbers are refused before any SMS is sent")
  void invalidNumbers() throws Exception {
    for (var bad : new String[] {"12345", "5876543210", "98765432100", "abcdefghij"}) {
      post(SEND, Map.of("mobileNumber", bad))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
    }
    assertThat(jdbc.sql("SELECT count(*) FROM identity.otp_challenge").query(Long.class).single())
        .isEqualTo(3); // the sample challenges only
  }

  @Test
  @DisplayName("the send response never contains the OTP and masks the number")
  void sendResponse() throws Exception {
    var response = body(expectOk(post(SEND, Map.of("mobileNumber", SUNITA))));
    var otp = sms.lastOtp("+91" + SUNITA);

    assertThat(response.toString()).doesNotContain(otp).doesNotContain("9437000001");
    assertThat(response.get("maskedMobile").asText()).endsWith("0001");
    assertThat(response.get("resendAfterSeconds").asLong()).isEqualTo(30);
  }

  @Test
  @DisplayName("only an HMAC of the OTP is stored")
  void otpIsHashed() {
    var otp = requestOtp(SUNITA);
    var stored =
        jdbc.sql(
                """
                SELECT otp_hmac FROM identity.otp_challenge
                 WHERE mobile_e164 = ? ORDER BY created_at DESC LIMIT 1
                """)
            .param("+91" + SUNITA)
            .query(String.class)
            .single();
    assertThat(stored).isNotEqualTo(otp).hasSize(64);
    assertThat(redisDump()).doesNotContain(otp).doesNotContain("9437000001");
  }

  @Test
  @DisplayName("a second OTP within 30 seconds is refused with Retry-After")
  void resendCooldown() throws Exception {
    requestOtp(SUNITA);
    post(SEND, Map.of("mobileNumber", SUNITA))
        .andExpect(status().isTooManyRequests())
        .andExpect(header().exists("Retry-After"))
        .andExpect(jsonPath("$.errorCode").value("HRAUTH008"));

    clearOtpCooldowns();
    requestOtp(SUNITA);
  }

  @Test
  @DisplayName("a wrong OTP reports the attempts left; the third locks the number for 15 minutes")
  void wrongOtpLock() throws Exception {
    var otp = requestOtp(SUNITA);
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", wrongCode(otp)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH001"));
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", wrongCode(otp)))
        .andExpect(status().isUnauthorized());
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", wrongCode(otp)))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH007"));

    // Locked: even the right code and a new OTP are refused.
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", otp))
        .andExpect(status().isTooManyRequests());
    clearOtpCooldowns();
    post(SEND, Map.of("mobileNumber", SUNITA)).andExpect(status().isTooManyRequests());
    // One event for the lock itself, one for the code refused while locked.
    assertThat(mobileEvents("0001", "otp_locked")).isEqualTo(2);

    clock.advance(Duration.ofMinutes(15));
    signInConsumer(SUNITA);
  }

  @Test
  @DisplayName("the number locked in the sample data cannot get an OTP")
  void sampleLockedNumber() throws Exception {
    // The sample lock ends 5 minutes after the test database template was built. Renew it, so
    // the test does not depend on how long the suite ran before it.
    jdbc.sql(
            """
            UPDATE identity.otp_throttle SET locked_until = now() + interval '5 minutes'
             WHERE mobile_e164 = '+91' || ?
            """)
        .param(LOCKED_NUMBER)
        .update();
    post(SEND, Map.of("mobileNumber", LOCKED_NUMBER))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH007"));
  }

  @Test
  @DisplayName("an OTP works once only")
  void singleUse() throws Exception {
    var otp = requestOtp(SUNITA);
    expectOk(post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", otp)));
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", otp))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH002"));
  }

  @Test
  @DisplayName("an OTP expires after 5 minutes")
  void expiry() throws Exception {
    var otp = requestOtp(SUNITA);
    clock.advance(Duration.ofMinutes(5).plusSeconds(1));
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", otp))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH002"));
  }

  @Test
  @DisplayName("an OTP sent to one number cannot sign in another")
  void otherNumber() throws Exception {
    var otp = requestOtp(SUNITA);
    post(VERIFY, Map.of("mobileNumber", RAJESH, "otp", otp)).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("the dev code 123456 from the sample data is useless")
  void sampleChallengeIsUseless() throws Exception {
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", "123456"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH002"));
  }

  @Test
  @DisplayName("a disabled account cannot sign in")
  void disabledAccount() throws Exception {
    jdbc.sql("UPDATE identity.user_account SET status = 'disabled' WHERE mobile_e164 = ?")
        .param("+91" + SUNITA)
        .update();
    var otp = requestOtp(SUNITA);
    post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", otp))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH010"));
  }

  @Test
  @DisplayName("an SMS outage gives 503 and leaves no usable OTP behind")
  void smsOutage() throws Exception {
    sms.setFailing(true);
    post(SEND, Map.of("mobileNumber", NEW_NUMBER)).andExpect(status().isServiceUnavailable());
    assertThat(
            jdbc.sql("SELECT count(*) FROM identity.otp_challenge WHERE mobile_e164 = ?")
                .param("+91" + NEW_NUMBER)
                .query(Long.class)
                .single())
        .isZero();
  }

  @Test
  @DisplayName("one number may receive 5 OTPs an hour")
  void perMobileLimit() throws Exception {
    for (int i = 0; i < 5; i++) {
      requestOtp(NEW_NUMBER);
      clearOtpCooldowns();
    }
    post(SEND, Map.of("mobileNumber", NEW_NUMBER)).andExpect(status().isTooManyRequests());
  }

  @Test
  @DisplayName("one IP address may request 20 OTPs an hour")
  void perIpLimit() throws Exception {
    for (int i = 0; i < 20; i++) {
      postFrom(SEND, Map.of("mobileNumber", "98765432" + String.format("%02d", i)), "203.0.113.50");
    }
    postFrom(SEND, Map.of("mobileNumber", "9876543299"), "203.0.113.50")
        .andExpect(status().isTooManyRequests())
        .andExpect(header().exists("Retry-After"));
  }

  /** Counts events by the last four digits; the audit trail stores masked numbers only. */
  private long mobileEvents(String lastFour, String event) {
    return jdbc.sql(
            "SELECT count(*) FROM identity.login_event WHERE mobile_e164 LIKE ? AND event = ?")
        .param("%" + lastFour)
        .param(event)
        .query(Long.class)
        .single();
  }

  private long signIns(String userId) {
    return jdbc.sql(
            "SELECT count(*) FROM identity.login_event WHERE user_id = ?::uuid AND event = 'sign_in'")
        .param(userId)
        .query(Long.class)
        .single();
  }

  private static JsonNode find(JsonNode patients, String patientId) {
    for (var patient : patients) {
      if (patient.get("patientId").asText().equals(patientId)) {
        return patient;
      }
    }
    throw new AssertionError("No patient " + patientId + " in " + patients);
  }
}
