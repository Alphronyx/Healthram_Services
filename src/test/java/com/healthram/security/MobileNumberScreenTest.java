/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.healthram.support.SecurityIntegrationTest;

/**
 * Screen 1.2 (enter mobile number), BR-ENR-001, BR-ENR-003, BR-GAP-036: the OTP rules the screen
 * shows, the "Prefer to sign up by phone?" helpline, and the send-OTP request itself.
 */
class MobileNumberScreenTest extends SecurityIntegrationTest {

  private static final String APP_CONFIG = "/v1/app-config";
  private static final String HELPLINE = "/v1/admin/support-contact";
  private static final String OPS = "deepak.rath@healthram.in";
  private static final String ADMIN = "sanjay.mishra@healthram.in";
  private static final String SUPPORT_AGENT = "ayesha.khan@healthram.in";

  /** 10:00 in India. */
  private static final Instant MORNING_IST = Instant.parse("2026-12-15T04:30:00Z");

  /** 21:30 in India. */
  private static final Instant NIGHT_IST = Instant.parse("2026-12-15T16:00:00Z");

  // ── App settings ────────────────────────────────────────────────────────

  @Test
  @DisplayName("the OTP rules come from the server: 6 digits, 5 minutes, resend after 30 s")
  void otpRules() throws Exception {
    perform(MockMvcRequestBuilders.get(APP_CONFIG))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("max-age=300")))
        .andExpect(jsonPath("$.otp.length").value(6))
        .andExpect(jsonPath("$.otp.validitySeconds").value(300))
        .andExpect(jsonPath("$.otp.resendAfterSeconds").value(30))
        .andExpect(jsonPath("$.otp.maxAttempts").value(3))
        .andExpect(jsonPath("$.otp.lockoutMinutes").value(15))
        .andExpect(jsonPath("$.deviceSignIn.pinLength").value(4));
  }

  @Test
  @DisplayName("with no helpline set up, none is sent and the app hides the card")
  void noHelpline() throws Exception {
    perform(MockMvcRequestBuilders.get(APP_CONFIG))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.supportPhone").doesNotExist());
  }

  // ── The helpline ────────────────────────────────────────────────────────

  @Test
  @DisplayName("ops sets the helpline; every app gets it, with whether it is answered now")
  void helpline() throws Exception {
    clock.set(MORNING_IST);
    var ops = staffToken(OPS);

    expectOk(put(ops, helpline("08:00", "20:00", true)))
        .andExpect(jsonPath("$.displayNumber").value("1800-123-4567"));

    perform(MockMvcRequestBuilders.get(APP_CONFIG))
        .andExpect(jsonPath("$.supportPhone.phoneE164").value("+9118001234567"))
        .andExpect(jsonPath("$.supportPhone.displayNumber").value("1800-123-4567"))
        .andExpect(jsonPath("$.supportPhone.opensAt").value("08:00:00"))
        .andExpect(jsonPath("$.supportPhone.closesAt").value("20:00:00"))
        .andExpect(jsonPath("$.supportPhone.timeZone").value("Asia/Kolkata"))
        .andExpect(jsonPath("$.supportPhone.answeredNow").value(true));

    clock.set(NIGHT_IST);
    perform(MockMvcRequestBuilders.get(APP_CONFIG))
        .andExpect(jsonPath("$.supportPhone.answeredNow").value(false));

    assertThat(
            jdbc.sql("select updated_by::text from ref.support_contact")
                .query(String.class)
                .single())
        .isEqualTo("e0000000-0000-4000-8000-000000000006");
  }

  @Test
  @DisplayName("a 24-hour helpline is always answered; a changed number replaces the old one")
  void helplineChange() throws Exception {
    clock.set(NIGHT_IST);
    var admin = staffToken(ADMIN);
    expectOk(put(admin, helpline("08:00", "20:00", true)));

    var change = helpline(null, null, true);
    change.put("phoneE164", "+919437123456");
    change.put("displayNumber", "94371 23456");
    expectOk(put(admin, change));

    perform(MockMvcRequestBuilders.get(APP_CONFIG))
        .andExpect(jsonPath("$.supportPhone.displayNumber").value("94371 23456"))
        .andExpect(jsonPath("$.supportPhone.opensAt").doesNotExist())
        .andExpect(jsonPath("$.supportPhone.answeredNow").value(true));
    assertThat(jdbc.sql("select count(*) from ref.support_contact").query(Long.class).single())
        .isEqualTo(1);
  }

  @Test
  @DisplayName("a helpline that is turned off is hidden from the apps")
  void helplineOff() throws Exception {
    var ops = staffToken(OPS);
    expectOk(put(ops, helpline("08:00", "20:00", false)))
        .andExpect(jsonPath("$.active").value(false));

    perform(MockMvcRequestBuilders.get(APP_CONFIG))
        .andExpect(jsonPath("$.supportPhone").doesNotExist());
  }

  @Test
  @DisplayName("bad numbers and half-given hours are refused")
  void helplineValidation() throws Exception {
    var ops = staffToken(OPS);

    var notE164 = helpline("08:00", "20:00", true);
    notE164.put("phoneE164", "1800-123-4567");
    put(ops, notE164)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));

    put(ops, helpline("08:00", null, true)).andExpect(status().isBadRequest());
    put(ops, helpline("08:00", "08:00", true)).andExpect(status().isBadRequest());

    var script = helpline("08:00", "20:00", true);
    script.put("displayNumber", "<b>call</b>");
    put(ops, script).andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("only ops and admin can change the helpline; patients and other staff cannot")
  void helplinePermission() throws Exception {
    put(staffToken(SUPPORT_AGENT), helpline("08:00", "20:00", true))
        .andExpect(status().isForbidden());
    put(signInConsumer("9437000001").get("accessToken").asText(), helpline("08:00", "20:00", true))
        .andExpect(status().isForbidden());
    perform(
            MockMvcRequestBuilders.put(HELPLINE)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(helpline("08:00", "20:00", true))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("overnight hours (22:00 to 06:00) are answered across midnight")
  void overnightHours() {
    var contact = com.healthram.domain.reference.entity.SupportContact.create("patient_helpline");
    contact.update(
        "+9118001234567", "1800-123-4567", LocalTime.of(22, 0), LocalTime.of(6, 0), true, null);

    assertThat(contact.isAnsweredAt(LocalTime.of(23, 0))).isTrue();
    assertThat(contact.isAnsweredAt(LocalTime.of(2, 0))).isTrue();
    assertThat(contact.isAnsweredAt(LocalTime.of(6, 0))).isFalse();
    assertThat(contact.isAnsweredAt(LocalTime.of(12, 0))).isFalse();
    assertThat(contact.isAnsweredAt(LocalTime.of(22, 0))).isTrue();
  }

  // ── Send OTP ────────────────────────────────────────────────────────────

  @Test
  @DisplayName("the answer is the same for a new and a registered number, so it reveals neither")
  void noAccountEnumeration() throws Exception {
    var registered = body(expectOk(post("/v1/auth/otp", Map.of("mobileNumber", "9437000001"))));
    var unknown = body(expectOk(post("/v1/auth/otp", Map.of("mobileNumber", "9876543210"))));

    assertThat(unknown.properties().stream().map(Map.Entry::getKey))
        .containsExactlyElementsOf(
            registered.properties().stream().map(Map.Entry::getKey).toList());
    assertThat(registered.get("maskedMobile").asText()).isEqualTo("+91******0001");
    assertThat(unknown.get("resendAfterSeconds").asLong()).isEqualTo(30);
  }

  @ParameterizedTest
  @ValueSource(strings = {"98765 43210", "+91 98765-43210", "098765 43210", "919876543210"})
  @DisplayName("a number typed with spaces, dashes, 0 or +91 is accepted")
  void numberFormats(String typed) throws Exception {
    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", typed)))
        .andExpect(jsonPath("$.maskedMobile").value("+91******3210"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"12345", "5876543210", "98765432101", "+14155550100", "98765abcde", ""})
  @DisplayName("anything but a 10-digit Indian mobile number is refused, and no SMS is sent")
  void badNumbers(String typed) throws Exception {
    post("/v1/auth/otp", Map.of("mobileNumber", typed))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
    assertThat(sms.sentCount("+91" + typed)).isZero();
  }

  @Test
  @DisplayName("the Terms of Use are not asked for here (they are accepted once, on 1.12)")
  void noTermsOnThisScreen() throws Exception {
    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", "9876543210")));
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private static Map<String, Object> helpline(String opensAt, String closesAt, boolean active) {
    var body = new HashMap<String, Object>();
    body.put("phoneE164", "+9118001234567");
    body.put("displayNumber", "1800-123-4567");
    body.put("opensAt", opensAt);
    body.put("closesAt", closesAt);
    body.put("active", active);
    return body;
  }

  private ResultActions put(String token, Object body) throws Exception {
    return perform(
        MockMvcRequestBuilders.put(HELPLINE)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }
}
