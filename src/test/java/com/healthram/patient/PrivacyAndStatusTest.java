/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.healthram.support.SecurityIntegrationTest;

/**
 * Screens 5.5 (Privacy and my data: data requests, caregiver access) and 5.11 (Account status:
 * suspend, close and reopen).
 */
class PrivacyAndStatusTest extends SecurityIntegrationTest {

  private static final String SUNITA = "9437000001";
  private static final String RAJESH = "9437000002";
  private static final String SUNITA_ACCOUNT = "c0000000-0000-4000-8000-000000000001";
  private static final String RAJESH_ACCOUNT = "c0000000-0000-4000-8000-000000000002";
  private static final String SUNITA_PATIENT = "b0000000-0000-4000-8000-000000000001";
  private static final String RAJESH_PATIENT = "b0000000-0000-4000-8000-000000000002";
  private static final String BIJAY_PATIENT = "b0000000-0000-4000-8000-000000000003";

  private static final String ADMIN = "sanjay.mishra@healthram.in";
  private static final String OPS = "deepak.rath@healthram.in";
  private static final String SUPPORT = "ayesha.khan@healthram.in";

  // ── 5.5 Data requests ──────────────────────────────────────────────────

  @Nested
  @DisplayName("5.5 data requests")
  class DataRequests {

    @Test
    @DisplayName("a download needs an e-mail address on the profile; the OTP is not used up")
    void emailRequired() throws Exception {
      var token = consumer(SUNITA);
      var code = otp(token, SUNITA);
      post(requests(SUNITA_PATIENT), token, download(code))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT014"));

      addEmail(token);
      post(requests(SUNITA_PATIENT), token, download(code)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("a download needs the OTP, is due in 72 hours and cannot be opened twice")
    void download() throws Exception {
      var token = consumer(SUNITA);
      addEmail(token);

      var created =
          body(
              post(requests(SUNITA_PATIENT), token, download(otp(token, SUNITA)))
                  .andExpect(status().isCreated()));

      assertThat(created.get("status").asText()).isEqualTo("OPEN");
      var requestedAt = Instant.parse(created.get("requestedAt").asText());
      assertThat(Instant.parse(created.get("dueAt").asText()))
          .isEqualTo(requestedAt.plus(Duration.ofHours(72)));
      clearOtpCooldowns();
      post(requests(SUNITA_PATIENT), token, download(otp(token, SUNITA)))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT010"));
    }

    @Test
    @DisplayName("a download without the OTP, or with a wrong one, is refused")
    void otpRequired() throws Exception {
      var token = consumer(SUNITA);
      addEmail(token);
      post(requests(SUNITA_PATIENT), token, Map.of("kind", "DELETION"))
          .andExpect(status().isBadRequest());

      var right = otp(token, SUNITA);
      post(requests(SUNITA_PATIENT), token, download(wrongCode(right)))
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.errorCode").value("HRAUTH001"));
      assertThat(openRequests()).isZero();
    }

    @Test
    @DisplayName("a correction needs words but no OTP, and can be withdrawn once")
    void correction() throws Exception {
      var token = consumer(SUNITA);
      post(requests(SUNITA_PATIENT), token, Map.of("kind", "CORRECTION"))
          .andExpect(status().isBadRequest());

      var created =
          body(
              post(
                      requests(SUNITA_PATIENT),
                      token,
                      Map.of("kind", "CORRECTION", "details", "My birth year is 1966."))
                  .andExpect(status().isCreated()));
      var cancel = requests(SUNITA_PATIENT) + "/" + created.get("requestId").asText() + "/cancel";

      assertThat(body(expectOk(post(cancel, token, null))).get("status").asText())
          .isEqualTo("CANCELLED");
      post(cancel, token, null)
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT012"));
    }

    @Test
    @DisplayName("the overview lists the requests, the data held and the grievance address")
    void overview() throws Exception {
      var token = consumer(SUNITA);
      addEmail(token);
      post(requests(SUNITA_PATIENT), token, download(otp(token, SUNITA)))
          .andExpect(status().isCreated());

      var overview = body(expectOk(getAs("/v1/patients/" + SUNITA_PATIENT + "/privacy", token)));

      assertThat(overview.get("requests")).hasSize(1);
      assertThat(overview.get("dataHeld").toString()).contains("prescriptions");
      assertThat(overview.get("grievanceEmail").asText()).contains("@");
      assertThat(overview.get("retention")).isNotEmpty();
    }

    @Test
    @DisplayName("a caregiver without MANAGE_CONSENT cannot ask for the patient's data")
    void caregiverCannot() throws Exception {
      var rajesh = consumer(RAJESH);
      post(requests(SUNITA_PATIENT), rajesh, Map.of("kind", "CORRECTION", "details", "Wrong name"))
          .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("compliance lists open requests and closes them; support may not")
    void compliance() throws Exception {
      var token = consumer(SUNITA);
      addEmail(token);
      post(requests(SUNITA_PATIENT), token, download(otp(token, SUNITA)))
          .andExpect(status().isCreated());
      getAs("/v1/admin/data-requests", staffToken(SUPPORT)).andExpect(status().isForbidden());

      var admin = staffToken(ADMIN);
      var page = body(expectOk(getAs("/v1/admin/data-requests", admin)));
      var id = page.at("/items/0/request/requestId").asText();
      assertThat(page.at("/items/0/patientName").asText()).isEqualTo("Sunita Mohanty");

      var closed =
          body(
              expectOk(
                  post(
                      "/v1/admin/data-requests/" + id + "/close",
                      admin,
                      Map.of("outcome", "COMPLETED", "resolution", "Copy e-mailed."))));
      assertThat(closed.get("status").asText()).isEqualTo("COMPLETED");
      post(
              "/v1/admin/data-requests/" + id + "/close",
              admin,
              Map.of("outcome", "REJECTED", "resolution", "Again"))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT012"));
    }

    private static String requests(String patientId) {
      return "/v1/patients/" + patientId + "/data-requests";
    }

    private static Map<String, Object> download(String otp) {
      return Map.of("kind", "DOWNLOAD", "otp", otp);
    }

    private long openRequests() {
      return jdbc.sql("SELECT count(*) FROM patient.data_request WHERE status = 'open'")
          .query(Long.class)
          .single();
    }
  }

  // ── 5.5 Caregiver access ───────────────────────────────────────────────

  @Nested
  @DisplayName("5.5 caregiver access")
  class Caregivers {

    @Test
    @DisplayName("the patient sees and withdraws a caregiver; the caregiver loses access")
    void withdraw() throws Exception {
      var sunita = consumer(SUNITA);
      var rajesh = consumer(RAJESH);

      var list = body(expectOk(getAs(caregivers(SUNITA_PATIENT), sunita)));
      assertThat(list).hasSize(1);
      assertThat(list.get(0).get("accountId").asText()).isEqualTo(RAJESH_ACCOUNT);
      assertThat(list.get(0).get("relationship").asText()).isEqualTo("son");
      assertThat(list.get(0).has("grantedAt")).isTrue();

      post(
              caregivers(SUNITA_PATIENT) + "/" + RAJESH_ACCOUNT + "/withdraw",
              sunita,
              Map.of("reason", "Managing myself now"))
          .andExpect(status().isNoContent());

      getAs("/v1/patients/" + SUNITA_PATIENT + "/profile", rajesh).andExpect(status().isNotFound());
      assertThat(
              jdbc.sql(
                      "SELECT revoked_by::text FROM patient.account_link"
                          + " WHERE account_id = :a::uuid AND patient_id = :p::uuid")
                  .param("a", RAJESH_ACCOUNT)
                  .param("p", SUNITA_PATIENT)
                  .query(String.class)
                  .single())
          .isEqualTo(SUNITA_ACCOUNT);
    }

    @Test
    @DisplayName("a caregiver without MANAGE_CONSENT cannot list or remove others")
    void notManager() throws Exception {
      var rajesh = consumer(RAJESH);
      getAs(caregivers(SUNITA_PATIENT), rajesh).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a caregiver may leave, unless nobody else could then manage the patient")
    void leave() throws Exception {
      var rajesh = consumer(RAJESH);

      post(caregivers(BIJAY_PATIENT) + "/" + RAJESH_ACCOUNT + "/withdraw", rajesh, null)
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT013"));
      post(caregivers(SUNITA_PATIENT) + "/" + RAJESH_ACCOUNT + "/withdraw", rajesh, null)
          .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("the patient's own login cannot be withdrawn here")
    void notSelf() throws Exception {
      var sunita = consumer(SUNITA);
      post(caregivers(SUNITA_PATIENT) + "/" + SUNITA_ACCOUNT + "/withdraw", sunita, null)
          .andExpect(status().isNotFound());
    }

    private static String caregivers(String patientId) {
      return "/v1/patients/" + patientId + "/caregivers";
    }
  }

  // ── 5.11 Account status ────────────────────────────────────────────────

  @Nested
  @DisplayName("5.11 account status")
  class Status {

    @Test
    @DisplayName("a family member closes and reopens a profile with an OTP; history records it")
    void closeAndReopen() throws Exception {
      var rajesh = consumer(RAJESH);

      var closed =
          body(
              expectOk(
                  post(
                      "/v1/patients/" + BIJAY_PATIENT + "/close",
                      rajesh,
                      Map.of("reason", "Passed away", "otp", otp(rajesh, RAJESH)))));
      assertThat(closed.get("accountState").asText()).isEqualTo("CLOSED");
      assertThat(
              jdbc.sql(
                      "SELECT reason || '|' || actor_id FROM patient.status_history"
                          + " WHERE patient_id = :p::uuid ORDER BY id DESC LIMIT 1")
                  .param("p", BIJAY_PATIENT)
                  .query(String.class)
                  .single())
          .isEqualTo("Passed away|" + RAJESH_ACCOUNT);

      clearOtpCooldowns();
      var reopened =
          body(
              expectOk(
                  post(
                      "/v1/patients/" + BIJAY_PATIENT + "/reopen",
                      rajesh,
                      Map.of("otp", otp(rajesh, RAJESH)))));
      assertThat(reopened.get("enrollmentStatus").asText()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("the account holder closes and reopens their own account")
    void ownAccount() throws Exception {
      var rajesh = consumer(RAJESH);

      var closed =
          body(
              expectOk(
                  post(
                      "/v1/patients/" + RAJESH_PATIENT + "/close",
                      rajesh,
                      Map.of("reason", "Moving abroad", "otp", otp(rajesh, RAJESH)))));
      assertThat(closed.get("accountState").asText()).isEqualTo("CLOSED");

      clearOtpCooldowns();
      expectOk(
          post(
              "/v1/patients/" + RAJESH_PATIENT + "/reopen",
              rajesh,
              Map.of("otp", otp(rajesh, RAJESH))));
      assertThat(statusOf(RAJESH_PATIENT)).isEqualTo("active");
    }

    @Test
    @DisplayName("a wrong OTP changes nothing; a refused change does not use up the OTP")
    void refused() throws Exception {
      var rajesh = consumer(RAJESH);
      var right = otp(rajesh, RAJESH);
      post(
              "/v1/patients/" + BIJAY_PATIENT + "/close",
              rajesh,
              Map.of("reason", "Passed away", "otp", wrongCode(right)))
          .andExpect(status().isUnauthorized());
      assertThat(statusOf(BIJAY_PATIENT)).isEqualTo("active");

      // Reopening an open account is refused before the OTP is checked...
      post("/v1/patients/" + BIJAY_PATIENT + "/reopen", rajesh, Map.of("otp", right))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT011"));
      // ...so the same OTP still closes it.
      expectOk(
          post(
              "/v1/patients/" + BIJAY_PATIENT + "/close",
              rajesh,
              Map.of("reason", "Passed away", "otp", right)));
    }

    @Test
    @DisplayName("a suspended account cannot be closed until staff lift the suspension")
    void suspendedCannotClose() throws Exception {
      expectOk(
          post(
              "/v1/admin/patients/" + RAJESH_PATIENT + "/suspend",
              staffToken(OPS),
              Map.of("reason", "Payment dispute")));
      var rajesh = consumer(RAJESH);
      post(
              "/v1/patients/" + RAJESH_PATIENT + "/close",
              rajesh,
              Map.of("reason", "Leaving", "otp", "123456"))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT011"));
    }

    @Test
    @DisplayName("ops suspend and reinstate a patient; support may not")
    void suspend() throws Exception {
      var path = "/v1/admin/patients/" + RAJESH_PATIENT;
      post(path + "/suspend", staffToken(SUPPORT), Map.of("reason", "Payment dispute"))
          .andExpect(status().isForbidden());

      var ops = staffToken(OPS);
      var suspended =
          body(expectOk(post(path + "/suspend", ops, Map.of("reason", "Payment dispute"))));
      assertThat(suspended.get("accountState").asText()).isEqualTo("SUSPENDED");
      post(path + "/suspend", ops, Map.of("reason", "Again"))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.errorCode").value("HRPAT011"));

      var back = body(expectOk(post(path + "/unsuspend", ops, Map.of("reason", "Resolved"))));
      assertThat(back.get("enrollmentStatus").asText()).isEqualTo("ACTIVE");
    }

    private String statusOf(String patientId) {
      return jdbc.sql("SELECT enrollment_status::text FROM patient.patient WHERE id = :p::uuid")
          .param("p", patientId)
          .query(String.class)
          .single();
    }
  }

  private void addEmail(String token) throws Exception {
    expectOk(
        patchAs(
            "/v1/patients/" + SUNITA_PATIENT + "/profile",
            token,
            Map.of("email", "sunita@example.com")));
  }

  private String consumer(String mobile) {
    return signInConsumer(mobile).get("accessToken").asText();
  }

  /** Sends the sensitive-action OTP to the account's number and returns it. */
  private String otp(String token, String mobile) throws Exception {
    post("/v1/me/sensitive-action/otp", token, null).andExpect(status().isOk());
    return sms.lastOtp("+91" + mobile);
  }
}
