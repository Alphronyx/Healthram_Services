/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.enrollment;

import static com.healthram.support.SignUpRequests.PRIVACY_EN;
import static com.healthram.support.SignUpRequests.TERMS_EN;
import static com.healthram.support.SignUpRequests.address;
import static com.healthram.support.SignUpRequests.adultDob;
import static com.healthram.support.SignUpRequests.consentChoices;
import static com.healthram.support.SignUpRequests.consents;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.healthram.support.SecurityIntegrationTest;
import com.healthram.support.SignUpRequests;

/**
 * Patient sign-up end to end (Flow B; screens 1.7–1.16, 5.1, 6.4–6.7): own profile, family members
 * with OTP consent, guardians for minors, and the profile in Account.
 */
class EnrollmentFlowTest extends SecurityIntegrationTest {

  private static final String CONSENTS = "/v1/enrollment/consents";
  private static final String SELF = "/v1/enrollment/self";
  private static final String FAMILY_OTP = "/v1/enrollment/family/otp";
  private static final String FAMILY = "/v1/enrollment/family";

  /** A number with no account in the sample data. */
  private static final String NEW_NUMBER = "9876543210";

  private static final String MOTHER_MOBILE = "9876500001";
  private static final String GUARDIAN_MOBILE = "9876500002";

  /** Sunita already has her own profile in the sample data. */
  private static final String SUNITA = "9437000001";

  // ── Consents step ───────────────────────────────────────────────────────

  @Test
  @DisplayName("the consents step shows the latest documents and six unticked purposes in order")
  void consentsStep() {
    var token = newAccountToken();

    var step = body(expectOk(getAs(CONSENTS, token)));

    assertThat(step.at("/terms/id").asText()).isEqualTo(TERMS_EN);
    assertThat(step.at("/privacy/id").asText()).isEqualTo(PRIVACY_EN);
    assertThat(step.at("/terms/title").asText()).isEqualTo("Terms of Use");
    assertThat(step.at("/privacy/version").asText()).isEqualTo("1.0");
    assertThat(step.at("/terms/sections").isMissingNode())
        .as("the full text is fetched only when the patient opens it")
        .isTrue();
    assertThat(step.get("options").findValuesAsText("kind"))
        .containsExactly(
            "HEALTH_DATA_PROCESSING",
            "PHARMACY_SHARING",
            "PAYMENT_PARTNER_SHARING",
            "WHATSAPP_REMINDERS",
            "WHATSAPP_ORDER_UPDATES",
            "MARKETING");
    assertThat(step.get("options").findValuesAsText("required"))
        .containsExactly("true", "true", "true", "false", "false", "false");
    var pharmacy = step.get("options").get(1);
    assertThat(pharmacy.get("title").asText())
        .isEqualTo("Share my prescription with the pharmacy that prepares and delivers my order");
    assertThat(pharmacy.get("explanation").asText()).isEqualTo("Required to deliver your order");
    assertThat(pharmacy.get("textId").asText()).isEqualTo("d1000000-0000-4000-8000-000000000002");
    assertThat(pharmacy.get("languageCode").asText()).isEqualTo("en");

    var hindi = body(expectOk(getAs(CONSENTS + "?language=hi", token)));
    assertThat(hindi.at("/terms/languageCode").asText()).isEqualTo("hi");
  }

  // ── Own profile ─────────────────────────────────────────────────────────

  @Test
  @DisplayName("Create account writes patient, consents, address, link and role in one go")
  void ownProfile() {
    var tokens = signInConsumer(NEW_NUMBER);
    var token = tokens.get("accessToken").asText();
    assertThat(tokens.get("nextStep").asText()).isEqualTo("ONBOARDING");

    var result = body(expect(post(SELF, token, selfRequest(adultDob(), "751001", null)), 201));

    var patient = result.get("patient");
    var patientId = patient.get("patientId").asText();
    assertThat(patient.get("uhid").asText()).startsWith("HR-");
    assertThat(patient.get("relationship").asText()).isEqualTo("SELF");
    assertThat(patient.get("enrollmentStatus").asText()).isEqualTo("PENDING_PHARMACIST");
    assertThat(patient.get("accountState").asText()).isEqualTo("ACTIVE");
    assertThat(patient.get("deliveryAvailable").asBoolean()).isTrue();
    assertThat(patient.get("scope")).hasSize(4);
    assertThat(result.get("nextStep").asText()).isEqualTo("HOME");
    assertThat(result.get("refreshTokens").asBoolean()).isTrue();

    // patient: own number, status history started -> pending_pharmacist
    assertThat(queryString("SELECT mobile_e164 FROM patient.patient WHERE id = ?::uuid", patientId))
        .isEqualTo("+91" + NEW_NUMBER);
    assertThat(
            jdbc.sql(
                    """
                    SELECT coalesce(from_status::text, '-') || '>' || to_status::text
                      FROM patient.status_history WHERE patient_id = ?::uuid ORDER BY id
                    """)
                .param(patientId)
                .query(String.class)
                .list())
        .containsExactly("->started", "started>pending_pharmacist");

    // consent ledger: terms, privacy and every purpose, declined ones recorded as false
    var ledger =
        jdbc.sql(
                """
                SELECT consent_type || '=' || granted FROM consent.consent_ledger
                 WHERE patient_id = ?::uuid ORDER BY consent_type
                """)
            .param(patientId)
            .query(String.class)
            .list();
    assertThat(ledger)
        .containsExactlyInAnyOrder(
            "terms=true",
            "privacy=true",
            "health_data_processing=true",
            "pharmacy_sharing=true",
            "payment_partner_sharing=true",
            "whatsapp_reminders=false",
            "whatsapp_order_updates=true",
            "marketing=false");
    assertThat(
            queryString(
                """
                SELECT terms_doc_id::text || '|' || capture_method || '|' || (evidence_ref LIKE 'session:%')
                  FROM consent.consent_ledger WHERE patient_id = ?::uuid AND consent_type = 'terms'
                """,
                patientId))
        .isEqualTo(TERMS_EN + "|app_otp|true");
    assertThat(
            queryString(
                """
                SELECT string_agg(coalesce(consent_text_id::text, '-'), ',' ORDER BY consent_type)
                  FROM consent.consent_ledger WHERE patient_id = ?::uuid
                """,
                patientId))
        .as("each purpose records the wording shown; terms and privacy point at their document")
        .isEqualTo(
            "d1000000-0000-4000-8000-000000000001,d1000000-0000-4000-8000-000000000006,"
                + "d1000000-0000-4000-8000-000000000003,d1000000-0000-4000-8000-000000000002,-,-,"
                + "d1000000-0000-4000-8000-000000000005,d1000000-0000-4000-8000-000000000004");

    // default address, state taken from the PIN code table
    assertThat(
            queryString(
                "SELECT state || '|' || is_default FROM patient.address WHERE patient_id = ?::uuid",
                patientId))
        .isEqualTo("Odisha|true");

    // the account: patient role, real name instead of the masked number
    var refreshed =
        body(
            expectOk(
                post(
                    "/v1/auth/token/refresh",
                    Map.of("refreshToken", tokens.get("refreshToken").asText()))));
    assertThat(jwtClaims(refreshed.get("accessToken").asText()).get("roles").toString())
        .contains("patient");
    var me = body(expectOk(getAs("/v1/me", refreshed.get("accessToken").asText())));
    assertThat(me.get("displayName").asText()).isEqualTo("Kamala Iyer");
    assertThat(me.get("patients")).hasSize(1);
    assertThat(me.at("/patients/0/self").asBoolean()).isTrue();

    // signing in again goes home
    clearOtpCooldowns();
    assertThat(signInConsumer(NEW_NUMBER).get("nextStep").asText()).isEqualTo("HOME");
  }

  @Test
  @DisplayName("an account has one own profile")
  void secondOwnProfile() throws Exception {
    var token = newAccountToken();
    expect(post(SELF, token, selfRequest(adultDob(), "751001", null)), 201);

    post(SELF, token, selfRequest(adultDob(), "751001", null))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRPAT001"));

    var sunita = signInConsumer(SUNITA).get("accessToken").asText();
    post(SELF, sunita, selfRequest(adultDob(), "751001", null))
        .andExpect(jsonPath("$.errorCode").value("HRPAT001"));
  }

  @Test
  @DisplayName("a required consent left unticked is refused and nothing is written")
  void requiredConsentMissing() throws Exception {
    var token = newAccountToken();
    var request = selfRequest(adultDob(), "751001", null);
    consents(request).put("choices", Map.of("HEALTH_DATA_PROCESSING", true, "MARKETING", true));

    post(SELF, token, request)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRCNS001"));
    assertThat(
            count("SELECT count(*) FROM patient.patient WHERE mobile_e164 = ?", "+91" + NEW_NUMBER))
        .isZero();
  }

  @Test
  @DisplayName("the Terms of Use and Privacy Policy must both be accepted")
  void termsNotAccepted() throws Exception {
    var token = newAccountToken();
    var request = selfRequest(adultDob(), "751001", null);
    consents(request).put("termsAndPrivacyAccepted", false);

    post(SELF, token, request).andExpect(jsonPath("$.errorCode").value("HRCNS001"));
  }

  @Test
  @DisplayName("accepting an older Terms of Use version asks the app to show the latest")
  void outdatedTerms() throws Exception {
    jdbc.sql(
            """
            INSERT INTO consent.legal_document (doc_type, version, language_code, title, sections)
            VALUES ('terms', '1.1', 'en', 'Terms of Use',
                    '[{"id":"a","heading":"A","blocks":[{"type":"paragraph","text":"New."}]}]')
            """)
        .update();
    var token = newAccountToken();

    post(SELF, token, selfRequest(adultDob(), "751001", null))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS002"));
  }

  @Test
  @DisplayName("an older or missing wording of a purpose asks the app to show the step again")
  void outdatedConsentText() throws Exception {
    var token = newAccountToken();
    var missing = selfRequest(adultDob(), "751001", null);
    consents(missing).put("optionTextIds", SignUpRequests.OPTION_TEXTS_EN.subList(0, 5));
    post(SELF, token, missing).andExpect(status().isBadRequest());

    var unknown = selfRequest(adultDob(), "751001", null);
    consents(unknown)
        .put(
            "optionTextIds",
            java.util.List.of(
                "d1000000-0000-4000-8000-000000000001", "d1000000-0000-4000-8000-000000000999"));
    post(SELF, token, unknown)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS003"));

    jdbc.sql(
            """
            INSERT INTO consent.consent_type_text
                   (consent_type, version, language_code, title, explanation, content_hash)
            VALUES ('marketing', '1.1', 'en', 'Health tips and offers by SMS and app', 'Optional', '')
            """)
        .update();
    post(SELF, token, selfRequest(adultDob(), "751001", null))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS003"));
    assertThat(
            count("SELECT count(*) FROM patient.patient WHERE mobile_e164 = ?", "+91" + NEW_NUMBER))
        .isZero();
  }

  @Test
  @DisplayName("an unknown PIN code needs a state; then sign-up works and delivery is not offered")
  void unservedPincode() throws Exception {
    var token = newAccountToken();

    post(SELF, token, selfRequest(adultDob(), "751003", null))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRPAT005"));

    var result = body(expect(post(SELF, token, selfRequest(adultDob(), "751003", "Odisha")), 201));
    assertThat(result.at("/patient/deliveryAvailable").asBoolean()).isFalse();
    assertThat(result.at("/patient/accountState").asText()).isEqualTo("ACTIVE");
  }

  @Test
  @DisplayName("someone under 18 cannot sign up alone")
  void minorSelf() throws Exception {
    var token = newAccountToken();
    post(SELF, token, selfRequest(LocalDate.now().minusYears(15), "751001", null))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRPAT002"));
  }

  // ── Family members ──────────────────────────────────────────────────────

  @Test
  @DisplayName("a family-only sign-up saves the account holder's name for \"Welcome back\"")
  void accountHolderName() {
    var token = newAccountToken();
    var otp = familyOtp(token, MOTHER_MOBILE, "PATIENT");
    var request = familyRequest("SON", adultDob(), MOTHER_MOBILE, null, otp);
    request.put("accountHolderName", "  Arjun Iyer ");

    expect(post(FAMILY, token, request), 201);

    var me = body(expectOk(getAs("/v1/me", token)));
    assertThat(me.get("displayName").asText()).isEqualTo("Arjun Iyer");
    assertThat(me.at("/patients/0/self").asBoolean()).isFalse();
  }

  @Test
  @DisplayName("a son adds his mother after she agrees by OTP; he may view and order, not consent")
  void adultFamilyMember() {
    var token = newAccountToken();
    var otp = familyOtp(token, MOTHER_MOBILE, "PATIENT");

    var request = familyRequest("SON", adultDob(), MOTHER_MOBILE, null, otp);
    var result = body(expect(post(FAMILY, token, request), 201));

    var patientId = result.at("/patient/patientId").asText();
    assertThat(result.at("/patient/relationship").asText()).isEqualTo("SON");
    assertThat(result.at("/patient/scope").toString())
        .contains("VIEW", "ORDER", "RECEIVE_REMINDERS")
        .doesNotContain("MANAGE_CONSENT");
    assertThat(result.at("/patient/guardianOnAccount").asBoolean()).isFalse();

    // her consents: given through his account, proved by the OTP to her phone
    assertThat(
            count(
                """
                SELECT count(*) FROM consent.consent_ledger
                 WHERE patient_id = ?::uuid AND given_by_account IS NOT NULL
                   AND otp_challenge_id IS NOT NULL
                """,
                patientId))
        .isEqualTo(9); // terms, privacy, 6 purposes, family_access
    assertThat(
            queryString(
                """
                SELECT c.consent_type FROM patient.account_link l
                  JOIN consent.consent_ledger c ON c.id = l.granted_via_consent_id
                 WHERE l.patient_id = ?::uuid
                """,
                patientId))
        .isEqualTo("family_access");
    assertThat(
            queryString(
                """
                SELECT o.purpose::text FROM consent.consent_ledger c
                  JOIN identity.otp_challenge o ON o.id = c.otp_challenge_id
                 WHERE c.patient_id = ?::uuid LIMIT 1
                """,
                patientId))
        .isEqualTo("family_consent");
    assertThat(
            count(
                """
                SELECT count(*) FROM identity.user_role r JOIN identity.user_account a ON a.id = r.user_id
                 WHERE a.mobile_e164 = ? AND r.role_code = 'caregiver' AND r.revoked_at IS NULL
                """,
                "+91" + NEW_NUMBER))
        .isOne();
  }

  @Test
  @DisplayName("a parent adds a child: the guardian consents by OTP and manages the child's record")
  void minorWithGuardian() {
    var token = newAccountToken();
    var otp = familyOtp(token, GUARDIAN_MOBILE, "GUARDIAN");
    var guardian =
        Map.of("name", "Ravi Iyer", "relationship", "FATHER", "mobileNumber", GUARDIAN_MOBILE);

    var request = familyRequest("PARENT", LocalDate.now().minusYears(10), null, guardian, otp);
    var result = body(expect(post(FAMILY, token, request), 201));

    var patientId = result.at("/patient/patientId").asText();
    assertThat(result.at("/patient/guardianOnAccount").asBoolean()).isTrue();
    assertThat(result.at("/patient/scope")).hasSize(4);
    assertThat(
            queryString(
                """
                SELECT relationship || '|' || (verified_at IS NOT NULL) || '|' || is_active
                  FROM patient.guardian WHERE patient_id = ?::uuid
                """,
                patientId))
        .isEqualTo("father|true|true");
    assertThat(
            count(
                """
                SELECT count(*) FROM consent.consent_ledger
                 WHERE patient_id = ?::uuid AND given_by_guardian_id IS NOT NULL
                   AND consent_type IN ('guardian_consent', 'family_access')
                """,
                patientId))
        .isEqualTo(2);
    // no phone of her own: the delivery person calls the parent
    assertThat(
            queryString(
                "SELECT recipient_mobile FROM patient.address WHERE patient_id = ?::uuid",
                patientId))
        .isEqualTo("+91" + NEW_NUMBER);
  }

  @Test
  @DisplayName("a wrong family OTP writes nothing; checks run before the OTP is used up")
  void familyChecks() throws Exception {
    var token = newAccountToken();
    var otp = familyOtp(token, MOTHER_MOBILE, "PATIENT");

    post(FAMILY, token, familyRequest("SON", adultDob(), MOTHER_MOBILE, null, wrongCode(otp)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH001"));
    // an adult needs her own number; the OTP is still unused afterwards
    post(FAMILY, token, familyRequest("SON", adultDob(), null, null, otp))
        .andExpect(jsonPath("$.errorCode").value("HRPAT004"));
    // a child needs a guardian
    post(FAMILY, token, familyRequest("PARENT", LocalDate.now().minusYears(8), null, null, otp))
        .andExpect(jsonPath("$.errorCode").value("HRPAT002"));
    // SELF is not a family member
    post(FAMILY, token, familyRequest("SELF", adultDob(), MOTHER_MOBILE, null, otp))
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
    assertThat(
            count(
                "SELECT count(*) FROM patient.patient WHERE mobile_e164 = ?",
                "+91" + MOTHER_MOBILE))
        .isZero();

    expect(post(FAMILY, token, familyRequest("SON", adultDob(), MOTHER_MOBILE, null, otp)), 201);
  }

  // ── Profile in Account ──────────────────────────────────────────────────

  @Test
  @DisplayName("the patient sees and edits their profile; a son may see but not edit his mother's")
  void profile() throws Exception {
    var token = newAccountToken();
    var own =
        body(expect(post(SELF, token, selfRequest(adultDob(), "751001", null)), 201))
            .at("/patient/patientId")
            .asText();
    var mother =
        body(expect(
                post(
                    FAMILY,
                    token,
                    familyRequest(
                        "SON",
                        adultDob(),
                        MOTHER_MOBILE,
                        null,
                        familyOtp(token, MOTHER_MOBILE, "PATIENT"))),
                201))
            .at("/patient/patientId")
            .asText();

    var profile = body(expectOk(getAs(profilePath(own), token)));
    assertThat(profile.get("fullName").asText()).isEqualTo("Kamala Iyer");
    assertThat(profile.get("mobile").asText()).endsWith("3210").doesNotContain("98765");
    assertThat(profile.get("accountState").asText()).isEqualTo("ACTIVE");
    assertThat(profile.at("/defaultAddress/pincode").asText()).isEqualTo("751001");

    var updated =
        body(
            expectOk(
                patch(
                    profilePath(own),
                    token,
                    Map.of(
                        "fullName",
                        "Kamala R. Iyer",
                        "languageCode",
                        "or",
                        "textSize",
                        "EXTRA_LARGE"))));
    assertThat(updated.get("fullName").asText()).isEqualTo("Kamala R. Iyer");
    assertThat(updated.get("languageCode").asText()).isEqualTo("or");
    assertThat(updated.get("textSize").asText()).isEqualTo("EXTRA_LARGE");

    expectOk(getAs(profilePath(mother), token));
    patch(profilePath(mother), token, Map.of("fullName", "Someone else"))
        .andExpect(status().isForbidden());

    var sunita = signInConsumer(SUNITA).get("accessToken").asText();
    getAs(profilePath(own), sunita).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("the PIN code check reports served, unknown and invalid PIN codes")
  void pincodeCheck() throws Exception {
    var token = newAccountToken();

    var served = body(expectOk(getAs("/v1/service-areas/751001", token)));
    assertThat(served.get("serviceable").asBoolean()).isTrue();
    assertThat(served.get("city").asText()).isEqualTo("Bhubaneswar");

    var unknown = body(expectOk(getAs("/v1/service-areas/751003", token)));
    assertThat(unknown.get("known").asBoolean()).isFalse();
    assertThat(unknown.get("serviceable").asBoolean()).isFalse();

    getAs("/v1/service-areas/12345", token).andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("sign-up needs a consumer token")
  void staffRefused() throws Exception {
    var staff = staffToken(firstActiveStaffEmail());
    getAs(CONSENTS, staff).andExpect(status().isForbidden());
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private String newAccountToken() {
    return signInConsumer(NEW_NUMBER).get("accessToken").asText();
  }

  private String familyOtp(String token, String mobile, String consentBy) {
    expectOk(post(FAMILY_OTP, token, Map.of("mobileNumber", mobile, "consentBy", consentBy)));
    return sms.lastOtp("+91" + mobile);
  }

  private static Map<String, Object> familyRequest(
      String relationship, LocalDate dob, String mobile, Map<String, ?> guardian, String otp) {
    var request = new HashMap<String, Object>();
    request.put("relationship", relationship);
    request.put("person", person(dob));
    if (mobile != null) {
      request.put("mobileNumber", mobile);
    }
    if (guardian != null) {
      request.put("guardian", guardian);
    }
    request.put("otp", otp);
    request.put("address", address("751001", null));
    request.put("consents", consentChoices());
    return request;
  }

  private static String profilePath(String patientId) {
    return "/v1/patients/" + patientId + "/profile";
  }

  private ResultActions patch(String path, String token, Object body) {
    try {
      return perform(
          MockMvcRequestBuilders.patch(path)
              .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
              .contentType(MediaType.APPLICATION_JSON)
              .content(objectMapper.writeValueAsString(body)));
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new IllegalStateException(e);
    }
  }

  private static ResultActions expect(ResultActions result, int status) {
    var response = result.andReturn().getResponse();
    if (response.getStatus() != status) {
      try {
        throw new AssertionError(
            "Expected "
                + status
                + " but got "
                + response.getStatus()
                + ": "
                + response.getContentAsString());
      } catch (java.io.UnsupportedEncodingException e) {
        throw new AssertionError(e);
      }
    }
    return result;
  }

  private String queryString(String sql, String param) {
    return jdbc.sql(sql).param(param).query(String.class).single();
  }

  private long count(String sql, String param) {
    return jdbc.sql(sql).param(param).query(Long.class).single();
  }

  private String firstActiveStaffEmail() {
    List<String> emails =
        jdbc.sql(
                """
                SELECT email FROM identity.user_account
                 WHERE realm = 'workforce' AND status = 'active' ORDER BY email LIMIT 1
                """)
            .query(String.class)
            .list();
    return emails.getFirst();
  }
}
