/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.consent.service.ConsentService;
import com.healthram.support.SecurityIntegrationTest;

/** Account &gt; Privacy and my data: seeing and changing a patient's consents. */
class PatientConsentsTest extends SecurityIntegrationTest {

  private static final String SUNITA = "9437000001";
  private static final String RAJESH = "9437000002";
  private static final String PRIYA = "9437000003";

  private static final String SUNITA_ACCOUNT = "c0000000-0000-4000-8000-000000000001";
  private static final String PRIYA_ACCOUNT = "c0000000-0000-4000-8000-000000000003";

  /** Sample data: terms and privacy accepted, health data granted, marketing withdrawn. */
  private static final String SUNITA_PATIENT = "b0000000-0000-4000-8000-000000000001";

  /** Priya's daughter, under 18: Priya holds MANAGE_CONSENT as her guardian. */
  private static final String ANANYA_PATIENT = "b0000000-0000-4000-8000-000000000004";

  private static final String MARKETING_TEXT = "d1000000-0000-4000-8000-000000000006";
  private static final String PHARMACY_TEXT = "d1000000-0000-4000-8000-000000000002";

  @Autowired private ConsentService consentService;

  @Test
  @DisplayName(
      "lists every purpose with its wording, the current decision and the versions accepted")
  void overview() throws Exception {
    var consents = body(getAs(path(SUNITA_PATIENT), token(SUNITA)).andExpect(status().isOk()));

    assertThat(kinds(consents))
        .containsExactly(
            "HEALTH_DATA_PROCESSING",
            "PHARMACY_SHARING",
            "PAYMENT_PARTNER_SHARING",
            "WHATSAPP_REMINDERS",
            "WHATSAPP_ORDER_UPDATES",
            "MARKETING");
    var health = purpose(consents, "HEALTH_DATA_PROCESSING");
    assertThat(health.get("granted").asBoolean()).isTrue();
    assertThat(health.at("/option/required").asBoolean()).isTrue();
    assertThat(health.at("/option/explanation").asText())
        .isEqualTo("Required to order prescription medicines");
    var marketing = purpose(consents, "MARKETING");
    assertThat(marketing.get("granted").asBoolean()).as("withdrawn 6 days ago").isFalse();
    assertThat(marketing.has("decidedAt")).isTrue();
    assertThat(marketing.at("/option/textId").asText()).isEqualTo(MARKETING_TEXT);
    var reminders = purpose(consents, "WHATSAPP_REMINDERS");
    assertThat(reminders.get("granted").asBoolean()).isFalse();
    assertThat(reminders.has("decidedAt")).as("never asked").isFalse();

    assertThat(consents.at("/acceptedTerms/id").asText())
        .isEqualTo("d0000000-0000-4000-8000-000000000001");
    assertThat(consents.at("/acceptedPrivacy/id").asText())
        .isEqualTo("d0000000-0000-4000-8000-000000000004");
  }

  @Test
  @DisplayName("turning a purpose on and off appends ledger rows that take effect at once")
  void toggle() throws Exception {
    var token = token(SUNITA);
    var patient = UUID.fromString(SUNITA_PATIENT);
    assertThat(consentService.isGranted(patient, ConsentKind.MARKETING)).isFalse();

    var on = body(change(SUNITA_PATIENT, "MARKETING", token, on(MARKETING_TEXT)));
    assertThat(purpose(on, "MARKETING").get("granted").asBoolean()).isTrue();
    assertThat(consentService.isGranted(patient, ConsentKind.MARKETING)).isTrue();
    assertThat(
            jdbc.sql(
                    """
                    SELECT granted || '|' || consent_text_id || '|' || given_by_account || '|'
                           || capture_method || '|' || (evidence_ref LIKE 'session:%') || '|'
                           || terms_doc_id || '|' || privacy_doc_id
                      FROM consent.consent_ledger
                     WHERE patient_id = ?::uuid AND consent_type = 'marketing'
                     ORDER BY id DESC LIMIT 1
                    """)
                .param(SUNITA_PATIENT)
                .query(String.class)
                .single())
        .isEqualTo(
            "true|"
                + MARKETING_TEXT
                + "|"
                + SUNITA_ACCOUNT
                + "|app_otp|true|d0000000-0000-4000-8000-000000000001"
                + "|d0000000-0000-4000-8000-000000000004");

    var rowsBefore = marketingRows();
    change(SUNITA_PATIENT, "MARKETING", token, on(MARKETING_TEXT)).andExpect(status().isOk());
    assertThat(marketingRows())
        .as("the same decision again is not a new row")
        .isEqualTo(rowsBefore);

    var off =
        body(
            change(SUNITA_PATIENT, "MARKETING", token, Map.of("granted", false, "channel", "WEB")));
    assertThat(purpose(off, "MARKETING").get("granted").asBoolean()).isFalse();
    assertThat(consentService.isGranted(patient, ConsentKind.MARKETING)).isFalse();
    assertThat(marketingRows()).isEqualTo(rowsBefore + 1);
    assertThat(
            jdbc.sql(
                    "SELECT capture_method || '|' || (consent_text_id IS NULL)"
                        + " FROM consent.consent_ledger WHERE patient_id = ?::uuid"
                        + " AND consent_type = 'marketing' ORDER BY id DESC LIMIT 1")
                .param(SUNITA_PATIENT)
                .query(String.class)
                .single())
        .as("withdrawing needs no wording")
        .isEqualTo("web_otp|true");
  }

  @Test
  @DisplayName("a required purpose cannot be withdrawn; it can be given")
  void requiredPurposes() throws Exception {
    var token = token(SUNITA);
    change(SUNITA_PATIENT, "HEALTH_DATA_PROCESSING", token, Map.of("granted", false))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS004"));
    change(SUNITA_PATIENT, "PHARMACY_SHARING", token, Map.of("granted", false))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS004"));

    var given = body(change(SUNITA_PATIENT, "PHARMACY_SHARING", token, on(PHARMACY_TEXT)));
    assertThat(purpose(given, "PHARMACY_SHARING").get("granted").asBoolean()).isTrue();
  }

  @Test
  @DisplayName("giving needs the latest wording of that purpose; other kinds are refused")
  void wording() throws Exception {
    var token = token(SUNITA);
    change(SUNITA_PATIENT, "MARKETING", token, Map.of("granted", true))
        .andExpect(status().isBadRequest());
    change(SUNITA_PATIENT, "MARKETING", token, on(PHARMACY_TEXT))
        .andExpect(status().isBadRequest());
    change(SUNITA_PATIENT, "MARKETING", token, on("d1000000-0000-4000-8000-000000000999"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS003"));
    change(SUNITA_PATIENT, "TERMS", token, Map.of("granted", true))
        .andExpect(status().isBadRequest());
    change(SUNITA_PATIENT, "SOMETHING", token, Map.of("granted", true))
        .andExpect(status().isBadRequest());
    change(SUNITA_PATIENT, "MARKETING", token, Map.of()).andExpect(status().isBadRequest());

    jdbc.sql(
            """
            INSERT INTO consent.consent_type_text
                   (consent_type, version, language_code, title, explanation, content_hash)
            VALUES ('marketing', '1.1', 'en', 'Health tips and offers by SMS and app', 'Optional', '')
            """)
        .update();
    change(SUNITA_PATIENT, "MARKETING", token, on(MARKETING_TEXT))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS003"));
    var latest = body(getAs(path(SUNITA_PATIENT), token));
    var newText = purpose(latest, "MARKETING").at("/option/textId").asText();
    assertThat(newText).isNotEqualTo(MARKETING_TEXT);
    change(SUNITA_PATIENT, "MARKETING", token, on(newText)).andExpect(status().isOk());
  }

  @Test
  @DisplayName("published wording cannot be changed or deleted")
  void wordingIsImmutable() {
    for (var sql :
        List.of(
            "UPDATE consent.consent_type_text SET title = 'Changed' WHERE id = '"
                + MARKETING_TEXT
                + "'",
            "DELETE FROM consent.consent_type_text WHERE id = '" + MARKETING_TEXT + "'")) {
      org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.sql(sql).update())
          .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }
    assertThat(
            jdbc.sql(
                    "SELECT content_hash = consent.consent_type_text_hash(title, explanation)"
                        + " FROM consent.consent_type_text WHERE id = ?::uuid")
                .param(MARKETING_TEXT)
                .query(Boolean.class)
                .single())
        .isTrue();
  }

  @Test
  @DisplayName("only the patient or a login with MANAGE_CONSENT sees and changes consents")
  void access() throws Exception {
    var rajesh = token(RAJESH);
    getAs(path(SUNITA_PATIENT), rajesh).andExpect(status().isForbidden());
    change(SUNITA_PATIENT, "MARKETING", rajesh, on(MARKETING_TEXT))
        .andExpect(status().isForbidden());

    var priya = token(PRIYA);
    getAs(path(SUNITA_PATIENT), priya).andExpect(status().isNotFound());

    var child =
        body(
            change(
                ANANYA_PATIENT,
                "WHATSAPP_REMINDERS",
                priya,
                on("d1000000-0000-4000-8000-000000000004")));
    assertThat(purpose(child, "WHATSAPP_REMINDERS").get("granted").asBoolean()).isTrue();
    assertThat(
            jdbc.sql(
                    "SELECT given_by_account::text FROM consent.consent_ledger"
                        + " WHERE patient_id = ?::uuid AND consent_type = 'whatsapp_reminders'")
                .param(ANANYA_PATIENT)
                .query(String.class)
                .single())
        .as("the guardian's login is recorded as who decided")
        .isEqualTo(PRIYA_ACCOUNT);
  }

  // ── Helpers ───────────────────────────────────────────────────────────

  private String token(String mobile) {
    return signInConsumer(mobile).get("accessToken").asText();
  }

  private static String path(String patientId) {
    return "/v1/patients/" + patientId + "/consents";
  }

  private static Map<String, Object> on(String textId) {
    return Map.of("granted", true, "textId", textId);
  }

  private ResultActions change(String patientId, String kind, String token, Object body)
      throws JsonProcessingException {
    return perform(
        MockMvcRequestBuilders.put(path(patientId) + "/" + kind)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private long marketingRows() {
    return jdbc.sql(
            "SELECT count(*) FROM consent.consent_ledger"
                + " WHERE patient_id = ?::uuid AND consent_type = 'marketing'")
        .param(SUNITA_PATIENT)
        .query(Long.class)
        .single();
  }

  private static List<String> kinds(JsonNode consents) {
    var kinds = new ArrayList<String>();
    consents.get("purposes").forEach(p -> kinds.add(p.at("/option/kind").asText()));
    return kinds;
  }

  private static JsonNode purpose(JsonNode consents, String kind) {
    for (var purpose : consents.get("purposes")) {
      if (purpose.at("/option/kind").asText().equals(kind)) {
        return purpose;
      }
    }
    throw new AssertionError("no purpose " + kind);
  }
}
