/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.patient;

import static com.healthram.support.SignUpRequests.adultDob;
import static com.healthram.support.SignUpRequests.selfRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.common.util.IndianTime;
import com.healthram.domain.patient.enums.MessageType;
import com.healthram.domain.patient.enums.NotificationChannel;
import com.healthram.domain.patient.service.NotificationPreferenceService;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Screens 5.1 (Account summary), 5.4 (Notifications), 5.6 (Signed-in devices) and the account
 * holder's name.
 */
class AccountSettingsTest extends SecurityIntegrationTest {

  private static final String NEW_NUMBER = "9876543210";
  private static final String SUNITA_PATIENT = "b0000000-0000-4000-8000-000000000001";

  @Autowired private NotificationPreferenceService notificationPreferences;

  // ── 5.1 Account summary ────────────────────────────────────────────────

  @Nested
  @DisplayName("5.1 account summary")
  class Summary {

    @Test
    @DisplayName("the own profile shows age, status, counts and an empty caregiver list")
    void ownProfile() throws Exception {
      var token = consumer(NEW_NUMBER);
      var patientId = signUp(token);

      var summary = body(expectOk(getAs("/v1/patients/" + patientId + "/summary", token)));

      assertThat(summary.get("fullName").asText()).isEqualTo("Kamala Iyer");
      assertThat(summary.get("age").asInt()).isEqualTo(IndianTime.ageInYears(adultDob(), clock));
      assertThat(summary.get("accountState").asText()).isEqualTo("ACTIVE");
      assertThat(summary.get("addressCount").asInt()).isEqualTo(1);
      assertThat(summary.get("currentMedicinesCount").asInt()).isZero();
      assertThat(summary.get("caregivers")).isEmpty();
      assertThat(summary.get("canEdit").asBoolean()).isTrue();
      assertThat(summary.get("notificationChannels").toString())
          .isEqualTo("[\"WHATSAPP\",\"APP\",\"SMS\"]");
      assertThat(summary.get("textSize").asText()).isEqualTo("NORMAL");
      assertThat(summary.get("highContrast").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("a caregiver without MANAGE_CONSENT does not see the other caregivers")
    void caregiverView() throws Exception {
      var rajesh = consumer("9437000002");

      var summary = body(expectOk(getAs("/v1/patients/" + SUNITA_PATIENT + "/summary", rajesh)));

      assertThat(summary.has("caregivers")).isFalse();
      assertThat(summary.get("canEdit").asBoolean()).isFalse();
      assertThat(summary.get("allergies").isArray()).isTrue();
    }
  }

  // ── 5.4 Notifications ──────────────────────────────────────────────────

  @Nested
  @DisplayName("5.4 notifications")
  class Notifications {

    @Test
    @DisplayName("defaults follow the consents given at sign-up")
    void defaults() throws Exception {
      var token = consumer(NEW_NUMBER);
      var patientId = signUp(token);

      var prefs = body(expectOk(getAs(path(patientId), token)));

      assertThat(channel(prefs, "ORDER_UPDATES")).isEqualTo("WHATSAPP");
      assertThat(channel(prefs, "DOSE_REMINDERS")).isEqualTo("APP");
      // No WhatsApp reminders consent: refill reminders go as app notifications.
      assertThat(channel(prefs, "REFILL_REMINDERS")).isEqualTo("APP");
      assertThat(channel(prefs, "HEALTH_TIPS")).isEqualTo("OFF");
      assertThat(prefs.get("quietFrom").asText()).isEqualTo("22:00");
      assertThat(prefs.get("quietTo").asText()).isEqualTo("07:00");
      assertThat(message(prefs, "ORDER_UPDATES").get("canTurnOff").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("essential messages cannot be off, and channels need their consents")
    void rules() throws Exception {
      var token = consumer(NEW_NUMBER);
      var path = path(signUp(token));

      patchAs(path, token, Map.of("channels", Map.of("ORDER_UPDATES", "OFF")))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
      patchAs(path, token, Map.of("channels", Map.of("DOSE_REMINDERS", "WHATSAPP")))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT009"));
      patchAs(path, token, Map.of("channels", Map.of("HEALTH_TIPS", "SMS")))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT009"));
      patchAs(path, token, Map.of("quietFrom", "23:00")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a change is saved and only what was sent changes")
    void save() throws Exception {
      var token = consumer(NEW_NUMBER);
      var patientId = signUp(token);

      var saved =
          body(
              expectOk(
                  patchAs(
                      path(patientId),
                      token,
                      Map.of(
                          "channels",
                          Map.of("DOSE_REMINDERS", "SMS"),
                          "missedDoseCall",
                          true,
                          "quietFrom",
                          "23:00",
                          "quietTo",
                          "06:00"))));

      assertThat(channel(saved, "DOSE_REMINDERS")).isEqualTo("SMS");
      assertThat(channel(saved, "ORDER_UPDATES")).isEqualTo("WHATSAPP");
      assertThat(saved.get("missedDoseCall").asBoolean()).isTrue();
      assertThat(saved.get("smsBackup").asBoolean()).isTrue();
      var again = body(expectOk(getAs(path(patientId), token)));
      assertThat(channel(again, "DOSE_REMINDERS")).isEqualTo("SMS");
      assertThat(again.get("quietFrom").asText()).isEqualTo("23:00");
    }

    @Test
    @DisplayName("a caregiver without MANAGE_CONSENT may look but not change")
    void caregiverCannotChange() throws Exception {
      var rajesh = consumer("9437000002");
      expectOk(getAs(path(SUNITA_PATIENT), rajesh));
      patchAs(path(SUNITA_PATIENT), rajesh, Map.of("smsBackup", false))
          .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("reminders wait for quiet hours to end; critical messages do not")
    void route() throws Exception {
      var token = consumer(NEW_NUMBER);
      var patientId = UUID.fromString(signUp(token));
      var night = IndianTime.today(clock).atTime(LocalTime.of(23, 30));
      clock.set(night.atZone(IndianTime.ZONE).toInstant());

      var reminder = notificationPreferences.route(patientId, MessageType.DOSE_REMINDERS, false);
      var delivery = notificationPreferences.route(patientId, MessageType.ORDER_UPDATES, true);
      var tips = notificationPreferences.route(patientId, MessageType.HEALTH_TIPS, false);

      assertThat(reminder.channel()).isEqualTo(NotificationChannel.APP);
      assertThat(reminder.holdUntil())
          .isEqualTo(
              LocalDate.from(night).plusDays(1).atTime(7, 0).atZone(IndianTime.ZONE).toInstant());
      assertThat(delivery.channel()).isEqualTo(NotificationChannel.WHATSAPP);
      assertThat(delivery.held()).isEmpty();
      assertThat(delivery.fallbacks())
          .containsExactly(NotificationChannel.SMS, NotificationChannel.APP);
      assertThat(tips.send()).isFalse();
    }

    private static String path(String patientId) {
      return "/v1/patients/" + patientId + "/notification-preferences";
    }

    private static JsonNode message(JsonNode prefs, String type) {
      for (var message : prefs.get("messages")) {
        if (message.get("type").asText().equals(type)) {
          return message;
        }
      }
      throw new AssertionError("no " + type);
    }

    private static String channel(JsonNode prefs, String type) {
      return message(prefs, type).get("channel").asText();
    }
  }

  // ── 5.6 Signed-in devices ──────────────────────────────────────────────

  @Test
  @DisplayName("5.6 sign out of all other devices keeps this one")
  void signOutOthers() throws Exception {
    var first = consumer("9437000004");
    clearOtpCooldowns();
    var second = consumer("9437000004");

    post("/v1/me/sessions/sign-out-others", second, null).andExpect(status().isNoContent());

    assertThat(body(expectOk(getAs("/v1/me/sessions", second)))).hasSize(1);
    getAs("/v1/me", first).andExpect(status().isUnauthorized());
  }

  // ── Account holder's name ──────────────────────────────────────────────

  @Nested
  @DisplayName("account holder's name")
  class AccountName {

    @Test
    @DisplayName("an account without its own profile may set its name")
    void familyOnly() throws Exception {
      var priya = consumer("9437000003");

      var me = body(expectOk(patchAs("/v1/me", priya, Map.of("displayName", "  Priya Das  "))));

      assertThat(me.get("displayName").asText()).isEqualTo("Priya Das");
    }

    @Test
    @DisplayName("an account with its own profile takes the name from it")
    void fromProfile() throws Exception {
      var rajesh = consumer("9437000002");
      patchAs("/v1/me", rajesh, Map.of("displayName", "Raj"))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRAUTH022"));

      expectOk(
          patchAs(
              "/v1/patients/b0000000-0000-4000-8000-000000000002/profile",
              rajesh,
              Map.of("fullName", "Rajesh Kumar Mohanty")));

      assertThat(body(expectOk(getAs("/v1/me", rajesh))).get("displayName").asText())
          .isEqualTo("Rajesh Kumar Mohanty");
    }
  }

  private String consumer(String mobile) {
    return signInConsumer(mobile).get("accessToken").asText();
  }

  private String signUp(String token) throws Exception {
    var created =
        post("/v1/enrollment/self", token, selfRequest(adultDob(), "751001", null))
            .andExpect(status().isCreated());
    return body(created).at("/patient/patientId").asText();
  }
}
