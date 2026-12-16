/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.enrollment;

import static com.healthram.support.SignUpRequests.addressOf;
import static com.healthram.support.SignUpRequests.adultDob;
import static com.healthram.support.SignUpRequests.selfRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

import com.healthram.common.util.IndianTime;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Screens 1.7–1.9: the date of birth must be plausible, the address may carry the phone's location
 * or a map pin, and a sign-up where delivery has not started goes on the support call-back list.
 */
class AddressAndAreaScreenTest extends SecurityIntegrationTest {

  private static final String SELF = "/v1/enrollment/self";
  private static final String CALLBACKS = "/v1/admin/support-callbacks";
  private static final String NEW_NUMBER = "9876543210";
  private static final String SERVED = "751001";
  private static final String UNSERVED = "751003";

  private static final String SUPPORT = "ayesha.khan@healthram.in";
  private static final String OPS = "deepak.rath@healthram.in";
  private static final String ADMIN = "sanjay.mishra@healthram.in";

  // ── 1.7 Date of birth ───────────────────────────────────────────────────

  @Nested
  @DisplayName("date of birth")
  class DateOfBirth {

    @Test
    @DisplayName("a date more than 120 years ago is refused")
    void tooOld() throws Exception {
      post(SELF, newAccountToken(), selfRequest(LocalDate.of(1850, 1, 1), SERVED, null))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
    }

    @Test
    @DisplayName("today and future dates are refused, in India time")
    void notPast() throws Exception {
      var token = newAccountToken();
      var today = IndianTime.today(clock);
      post(SELF, token, selfRequest(today, SERVED, null)).andExpect(status().isBadRequest());
      post(SELF, token, selfRequest(today.plusDays(1), SERVED, null))
          .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("someone exactly 120 today may sign up")
    void oldestAllowed() throws Exception {
      var dob = IndianTime.today(clock).minusYears(120);
      post(SELF, newAccountToken(), selfRequest(dob, SERVED, null)).andExpect(status().isCreated());
    }
  }

  // ── 1.8 Location ────────────────────────────────────────────────────────

  @Nested
  @DisplayName("address location")
  class Location {

    @Test
    @DisplayName("the phone's location is kept with the address and shown on the profile")
    void kept() throws Exception {
      var token = newAccountToken();
      var request = selfRequest(adultDob(), SERVED, null);
      addressOf(request).put("location", location(20.2960587, 85.8245398, 12, "GPS"));

      var patientId = signUp(token, request);

      var address = profile(token, patientId).get("defaultAddress");
      assertThat(address.at("/location/latitude").asDouble()).isEqualTo(20.296059);
      assertThat(address.at("/location/longitude").asDouble()).isEqualTo(85.82454);
      assertThat(address.at("/location/accuracyMeters").asInt()).isEqualTo(12);
      assertThat(address.at("/location/source").asText()).isEqualTo("GPS");
    }

    @Test
    @DisplayName("a typed address has no location")
    void typed() throws Exception {
      var token = newAccountToken();
      var patientId = signUp(token, selfRequest(adultDob(), SERVED, null));

      assertThat(profile(token, patientId).get("defaultAddress").has("location")).isFalse();
    }

    @Test
    @DisplayName("a map pin needs no accuracy")
    void mapPin() throws Exception {
      var token = newAccountToken();
      var request = selfRequest(adultDob(), SERVED, null);
      var pin = location(20.3, 85.8, null, "MAP_PIN");
      addressOf(request).put("location", pin);

      var patientId = signUp(token, request);

      var location = profile(token, patientId).at("/defaultAddress/location");
      assertThat(location.get("source").asText()).isEqualTo("MAP_PIN");
      assertThat(location.has("accuracyMeters")).isFalse();
    }

    @Test
    @DisplayName("a location outside India, or without a source, is refused")
    void refused() throws Exception {
      var token = newAccountToken();
      var patientsBefore = patientCount();
      var abroad = selfRequest(adultDob(), SERVED, null);
      addressOf(abroad).put("location", location(51.5072, -0.1276, 10, "GPS"));
      post(SELF, token, abroad)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.errorCode").value("HRGEN001"));

      var noSource = selfRequest(adultDob(), SERVED, null);
      addressOf(noSource).put("location", location(20.3, 85.8, 10, null));
      post(SELF, token, noSource).andExpect(status().isBadRequest());

      assertThat(patientCount()).isEqualTo(patientsBefore);
    }
  }

  // ── 1.9 Support call-back ───────────────────────────────────────────────

  @Nested
  @DisplayName("support call-back")
  class Callback {

    @Test
    @DisplayName("a sign-up where delivery has not started goes on the support list")
    void unservedSignUp() throws Exception {
      var request = selfRequest(adultDob(), UNSERVED, "Odisha");
      addressOf(request).put("notifyWhenServed", true);
      var patientId = signUp(newAccountToken(), request);

      var page = body(expectOk(getAs(CALLBACKS, staffToken(SUPPORT))));

      assertThat(page.get("totalItems").asInt()).isEqualTo(1);
      var item = page.at("/items/0");
      assertThat(item.get("patientId").asText()).isEqualTo(patientId);
      assertThat(item.get("patientName").asText()).isEqualTo("Kamala Iyer");
      assertThat(item.get("uhid").asText()).isNotBlank();
      assertThat(item.get("callMobile").asText()).isEqualTo("+91" + NEW_NUMBER);
      assertThat(item.get("pincode").asText()).isEqualTo(UNSERVED);
      assertThat(item.get("city").asText()).isEqualTo("Bhubaneswar");
      assertThat(item.get("languageCode").asText()).isEqualTo("en");
      assertThat(item.get("smsRequested").asBoolean()).isTrue();
      assertThat(item.get("status").asText()).isEqualTo("OPEN");
      assertThat(item.has("outcome")).isFalse();
      assertThat(item.get("attemptCount").asInt()).isZero();
    }

    @Test
    @DisplayName("without the SMS tick the patient is still called")
    void withoutSms() throws Exception {
      var patientId = signUp(newAccountToken(), selfRequest(adultDob(), UNSERVED, "Odisha"));

      var item = body(expectOk(getAs(CALLBACKS, staffToken(SUPPORT)))).at("/items/0");
      assertThat(item.get("smsRequested").asBoolean()).isFalse();
      assertThat(
              jdbc.sql("SELECT count(*) FROM patient.delivery_waitlist WHERE patient_id = ?")
                  .param(UUID.fromString(patientId))
                  .query(Long.class)
                  .single())
          .isZero();
    }

    @Test
    @DisplayName("a sign-up where delivery has started needs no call")
    void servedSignUp() throws Exception {
      signUp(newAccountToken(), selfRequest(adultDob(), SERVED, null));

      var page = body(expectOk(getAs(CALLBACKS, staffToken(SUPPORT))));
      assertThat(page.get("totalItems").asInt()).isZero();
    }

    @Test
    @DisplayName("three unanswered calls close it as unreachable; then no more calls are taken")
    void unreachable() throws Exception {
      var id = openCallback();
      var support = staffToken(SUPPORT);

      for (int call = 1; call <= 2; call++) {
        var after = body(expectOk(post(calls(id), support, call("NO_ANSWER", "Switched off"))));
        assertThat(after.at("/callback/status").asText()).isEqualTo("OPEN");
        assertThat(after.at("/callback/attemptCount").asInt()).isEqualTo(call);
      }
      var closed = body(expectOk(post(calls(id), support, call("NO_ANSWER", null))));

      assertThat(closed.at("/callback/status").asText()).isEqualTo("CLOSED");
      assertThat(closed.at("/callback/outcome").asText()).isEqualTo("UNREACHABLE");
      assertThat(closed.at("/callback/closedAt").asText()).isNotBlank();
      assertThat(closed.get("calls")).hasSize(3);
      assertThat(closed.at("/calls/0/note").asText()).isEqualTo("Switched off");
      assertThat(closed.at("/calls/2").has("note")).isFalse();

      post(calls(id), support, call("REACHED", null))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT006"));

      assertThat(body(expectOk(getAs(CALLBACKS, support))).get("totalItems").asInt()).isZero();
      var closedList = body(expectOk(getAs(CALLBACKS + "?status=CLOSED", support)));
      assertThat(closedList.at("/items/0/id").asText()).isEqualTo(id);
    }

    @Test
    @DisplayName("reaching the patient closes it at once")
    void reached() throws Exception {
      var id = openCallback();
      var ops = staffToken(OPS);

      var closed =
          body(expectOk(post(calls(id), ops, call("REACHED", "Will order from Cuttack branch"))));

      assertThat(closed.at("/callback/outcome").asText()).isEqualTo("REACHED");
      assertThat(closed.at("/callback/attemptCount").asInt()).isEqualTo(1);
      var detail = body(expectOk(getAs(CALLBACKS + "/" + id, staffToken(ADMIN))));
      assertThat(detail.at("/calls/0/outcome").asText()).isEqualTo("REACHED");
      assertThat(detail.at("/calls/0/attemptedBy").asText()).isNotBlank();
    }

    @Test
    @DisplayName("a call needs an outcome; an unknown call-back is not found")
    void badCalls() throws Exception {
      var id = openCallback();
      var support = staffToken(SUPPORT);

      post(calls(id), support, Map.of("note", "hello")).andExpect(status().isBadRequest());
      post(calls(id), support, call("REACHED", "x".repeat(1001)))
          .andExpect(status().isBadRequest());
      post(calls(UUID.randomUUID().toString()), support, call("REACHED", null))
          .andExpect(status().isNotFound());
      getAs(CALLBACKS + "/" + UUID.randomUUID(), support).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("calls are never changed or deleted")
    void callsImmutable() throws Exception {
      var id = openCallback();
      expectOk(post(calls(id), staffToken(SUPPORT), call("NO_ANSWER", null)));

      assertThatThrownBy(
              () ->
                  jdbc.sql("UPDATE patient.support_callback_attempt SET note = 'changed'").update())
          .isInstanceOf(DataAccessException.class);
      assertThatThrownBy(() -> jdbc.sql("DELETE FROM patient.support_callback_attempt").update())
          .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("patients cannot see the list")
    void patientsRefused() throws Exception {
      var token = newAccountToken();
      getAs(CALLBACKS, token).andExpect(status().isForbidden());
    }
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private String newAccountToken() {
    return signInConsumer(NEW_NUMBER).get("accessToken").asText();
  }

  private String signUp(String token, Map<String, Object> request) throws Exception {
    var result = post(SELF, token, request).andExpect(status().isCreated());
    return body(result).at("/patient/patientId").asText();
  }

  private com.fasterxml.jackson.databind.JsonNode profile(String token, String patientId) {
    return body(expectOk(getAs("/v1/patients/" + patientId + "/profile", token)));
  }

  private String openCallback() throws Exception {
    signUp(newAccountToken(), selfRequest(adultDob(), UNSERVED, "Odisha"));
    return body(expectOk(getAs(CALLBACKS, staffToken(SUPPORT)))).at("/items/0/id").asText();
  }

  private long patientCount() {
    return jdbc.sql("SELECT count(*) FROM patient.patient").query(Long.class).single();
  }

  private static String calls(String id) {
    return CALLBACKS + "/" + id + "/calls";
  }

  private static Map<String, Object> call(String outcome, String note) {
    var call = new HashMap<String, Object>();
    call.put("outcome", outcome);
    if (note != null) {
      call.put("note", note);
    }
    return call;
  }

  private static Map<String, Object> location(
      double latitude, double longitude, Integer accuracy, String source) {
    var location = new HashMap<String, Object>();
    location.put("latitude", latitude);
    location.put("longitude", longitude);
    if (accuracy != null) {
      location.put("accuracyMeters", accuracy);
    }
    if (source != null) {
      location.put("source", source);
    }
    return location;
  }
}
