/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.enrollment;

import static com.healthram.support.SignUpRequests.adultDob;
import static com.healthram.support.SignUpRequests.consentChoices;
import static com.healthram.support.SignUpRequests.person;
import static com.healthram.support.SignUpRequests.selfRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.support.SecurityIntegrationTest;
import com.healthram.support.SignUpRequests;

/**
 * Sign-up as one flow: 1.7 → 1.8 (→ 1.9) → 1.10 → 1.11 → 1.12 → Create account. The answers to 1.10
 * and 1.11 are sent with Create account and saved with the profile, or not at all.
 */
class SignUpHealthAnswersTest extends SecurityIntegrationTest {

  private static final String SELF = "/v1/enrollment/self";
  private static final String FAMILY = "/v1/enrollment/family";
  private static final String NEW_NUMBER = "9876543210";
  private static final String MOTHER_MOBILE = "9876500001";

  private static final String PENICILLINS = "a0000000-0000-4000-8000-000000000001";
  private static final String LACTOSE = "a0000000-0000-4000-8000-000000000301";
  private static final String GLYCOMET = "9a000000-0000-4000-8000-000000000001";
  private static final String UNKNOWN = "a0000000-0000-4000-8000-0000000fffff";

  @Test
  @DisplayName("allergies, conditions, pregnancy and medicines are saved with the new profile")
  void savedWithProfile() throws Exception {
    var token = newAccountToken();
    var request = selfRequest(adultDob(), "751001", null);
    request.put("healthProfile", healthProfile("NO"));
    request.put("currentMedicines", medicines(GLYCOMET));

    var patientId = signUp(token, request);

    var health = body(expectOk(getAs(healthPath(patientId), token)));
    assertThat(health.get("answered").asBoolean()).isTrue();
    assertThat(health.get("hasAllergies").asText()).isEqualTo("YES");
    assertThat(health.get("allergies")).hasSize(3);
    assertThat(health.toString()).contains("Perfume", "Diabetes, high blood pressure");
    assertThat(health.get("pregnancy").asText()).isEqualTo("NO");

    var meds = body(expectOk(getAs(medicinesPath(patientId), token)));
    assertThat(meds.get("answered").asBoolean()).isTrue();
    assertThat(meds.get("takesMedicines").asBoolean()).isTrue();
    assertThat(meds.at("/medicines/0/medicineId").asText()).isEqualTo(GLYCOMET);

    var reportedBy =
        jdbc.sql(
                "SELECT DISTINCT reported_by::text FROM patient.allergy WHERE patient_id = ?::uuid")
            .param(patientId)
            .query(String.class)
            .list();
    assertThat(reportedBy).containsExactly(accountId(token));
  }

  @Test
  @DisplayName("Skip on 1.10 and 1.11: the profile is created and the questions stay unanswered")
  void skipped() throws Exception {
    var token = newAccountToken();
    var patientId = signUp(token, selfRequest(adultDob(), "751001", null));

    assertThat(body(expectOk(getAs(healthPath(patientId), token))).get("answered").asBoolean())
        .isFalse();
    assertThat(body(expectOk(getAs(medicinesPath(patientId), token))).get("answered").asBoolean())
        .isFalse();
  }

  @Test
  @DisplayName(
      "refused answers create nothing: unknown allergen, pregnancy for a man, bad medicine")
  void refusedCreateNothing() throws Exception {
    var token = newAccountToken();
    var before = patientCount();

    var unknown = selfRequest(adultDob(), "751001", null);
    unknown.put(
        "healthProfile",
        Map.of("hasAllergies", "YES", "allergies", List.of(Map.of("allergenId", UNKNOWN))));
    post(SELF, token, unknown)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));

    var man = selfRequest(adultDob(), "751001", null);
    man.put("person", male(adultDob()));
    man.put("healthProfile", Map.of("hasAllergies", "NO", "pregnancy", "NO"));
    post(SELF, token, man).andExpect(status().isBadRequest());

    var inconsistent = selfRequest(adultDob(), "751001", null);
    inconsistent.put(
        "healthProfile",
        Map.of("hasAllergies", "NO", "allergies", List.of(Map.of("allergenId", LACTOSE))));
    post(SELF, token, inconsistent).andExpect(status().isBadRequest());

    var badMedicine = selfRequest(adultDob(), "751001", null);
    badMedicine.put("currentMedicines", medicines(UNKNOWN));
    post(SELF, token, badMedicine).andExpect(status().isBadRequest());

    assertThat(patientCount()).isEqualTo(before);
  }

  @Test
  @DisplayName("a family member's answers are saved with their profile, as answered by the adder")
  void familyMember() throws Exception {
    var token = newAccountToken();
    var request = familyRequest(familyOtp(token));
    request.put(
        "healthProfile",
        Map.of("hasAllergies", "YES", "allergies", List.of(Map.of("allergenId", PENICILLINS))));
    request.put("currentMedicines", Map.of("takesMedicines", false));

    var result = post(FAMILY, token, request).andExpect(status().isCreated());
    var patientId = body(result).at("/patient/patientId").asText();

    var health = body(expectOk(getAs(healthPath(patientId), token)));
    assertThat(health.get("allergies")).hasSize(1);
    var meds = body(expectOk(getAs(medicinesPath(patientId), token)));
    assertThat(meds.get("takesMedicines").asBoolean()).isFalse();
  }

  @Test
  @DisplayName("a family member's answers are checked before the OTP is used")
  void familyOtpKept() throws Exception {
    var token = newAccountToken();
    var otp = familyOtp(token);
    var bad = familyRequest(otp);
    bad.put(
        "healthProfile",
        Map.of("hasAllergies", "YES", "allergies", List.of(Map.of("allergenId", UNKNOWN))));
    post(FAMILY, token, bad).andExpect(status().isBadRequest());

    // The same code still works: it was not used up by the refused request.
    post(FAMILY, token, familyRequest(otp)).andExpect(status().isCreated());
  }

  @Test
  @DisplayName("the 1.10 and 1.11 searches work while signing up, before any profile exists")
  void searchesBeforeProfile() {
    var token = newAccountToken();
    var allergens = body(expectOk(getAs("/v1/allergens?category=MEDICINE&q=peni", token)));
    assertThat(allergens.toString()).contains("Penicillin");
    var found = body(expectOk(getAs("/v1/medicines?q=glyco", token)));
    assertThat(found.toString()).contains("Glycomet");
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private String newAccountToken() {
    return signInConsumer(NEW_NUMBER).get("accessToken").asText();
  }

  private String signUp(String token, Map<String, Object> request) throws Exception {
    var result = post(SELF, token, request).andExpect(status().isCreated());
    return body(result).at("/patient/patientId").asText();
  }

  private String accountId(String token) {
    return body(expectOk(getAs("/v1/me", token))).get("accountId").asText();
  }

  private String familyOtp(String token) {
    expectOk(
        post(
            "/v1/enrollment/family/otp",
            token,
            Map.of("mobileNumber", MOTHER_MOBILE, "consentBy", "PATIENT")));
    return sms.lastOtp("+91" + MOTHER_MOBILE);
  }

  private long patientCount() {
    return jdbc.sql("SELECT count(*) FROM patient.patient").query(Long.class).single();
  }

  private static Map<String, Object> familyRequest(String otp) {
    var request = new HashMap<String, Object>();
    request.put("relationship", "SON");
    request.put("person", person(LocalDate.of(1954, 6, 2)));
    request.put("mobileNumber", MOTHER_MOBILE);
    request.put("otp", otp);
    request.put("address", SignUpRequests.address("751001", null));
    request.put("consents", consentChoices());
    return request;
  }

  private static Map<String, Object> male(LocalDate dob) {
    return Map.of("fullName", "Ravi Iyer", "dateOfBirth", dob.toString(), "gender", "MALE");
  }

  private static Map<String, Object> healthProfile(String pregnancy) {
    var answers = new HashMap<String, Object>();
    answers.put("hasAllergies", "YES");
    answers.put(
        "allergies",
        List.of(
            Map.of("allergenId", PENICILLINS),
            Map.of("allergenId", LACTOSE),
            Map.of("category", "OTHER", "freeText", "Perfume")));
    answers.put("conditions", "Diabetes, high blood pressure");
    answers.put("pregnancy", pregnancy);
    return answers;
  }

  private static Map<String, Object> medicines(String medicineId) {
    return Map.of(
        "takesMedicines",
        true,
        "medicines",
        List.of(
            Map.of(
                "medicineId", medicineId,
                "morning", true,
                "afternoon", false,
                "night", true,
                "foodTiming", "AFTER_FOOD")));
  }

  private static String healthPath(String patientId) {
    return "/v1/patients/" + patientId + "/health-profile";
  }

  private static String medicinesPath(String patientId) {
    return "/v1/patients/" + patientId + "/current-medicines";
  }
}
