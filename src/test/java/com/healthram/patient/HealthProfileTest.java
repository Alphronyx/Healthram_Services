/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.support.SecurityIntegrationTest;

/** Screen 1.10: allergen suggestions, and saving and reading a patient's health answers. */
class HealthProfileTest extends SecurityIntegrationTest {

  private static final String SUNITA = "9437000001";
  private static final String RAJESH = "9437000002";
  private static final String PRIYA = "9437000003";
  private static final String SUBHASHREE = "9437000004";

  private static final String RAJESH_ACCOUNT = "c0000000-0000-4000-8000-000000000002";
  private static final String SUBHASHREE_ACCOUNT = "c0000000-0000-4000-8000-000000000004";

  /** Sunita: female, 58; Rajesh is linked as her son with VIEW, ORDER and reminders only. */
  private static final String SUNITA_PATIENT = "b0000000-0000-4000-8000-000000000001";

  private static final String RAJESH_PATIENT = "b0000000-0000-4000-8000-000000000002";
  private static final String ANANYA_PATIENT = "b0000000-0000-4000-8000-000000000004";
  private static final String SUBHASHREE_PATIENT = "b0000000-0000-4000-8000-000000000006";

  private static final String PENICILLINS = "a0000000-0000-4000-8000-000000000001";
  private static final String LACTOSE = "a0000000-0000-4000-8000-000000000301";

  // ── Allergen suggestions ──────────────────────────────────────────────

  @Test
  @DisplayName("suggestions match names and other names, best match first, filtered by tab")
  void suggestions() throws Exception {
    var token = token(SUBHASHREE);

    var peni = allergens(token, "category", "MEDICINE", "q", "peni");
    peni.andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, private"));
    assertThat(names(body(peni))).startsWith("Penicillins", "Penicillin V");
    assertThat(body(peni).get(0).get("kind").asText()).isEqualTo("DRUG_CLASS");

    assertThat(names(body(allergens(token, "category", "MEDICINE", "q", "Crocin"))))
        .as("a brand name finds the medicine")
        .containsExactly("Paracetamol");
    assertThat(names(body(allergens(token, "category", "FOOD", "q", "milk"))))
        .as("the exact name comes first")
        .first()
        .isEqualTo("Milk");
    assertThat(names(body(allergens(token, "category", "FOOD", "q", "peni"))))
        .as("tabs filter by kind")
        .isEmpty();
    assertThat(names(body(allergens(token, "category", "OTHER", "q", "%%"))))
        .as("% is matched literally")
        .isEmpty();
  }

  @Test
  @DisplayName("suggestions refuse short text, bad limits and unknown tabs")
  void suggestionLimits() throws Exception {
    var token = token(SUBHASHREE);
    allergens(token, "category", "MEDICINE", "q", "p").andExpect(status().isBadRequest());
    allergens(token, "category", "MEDICINE", "q", " p ").andExpect(status().isBadRequest());
    allergens(token, "category", "MEDICINE", "q", "pen", "limit", "21")
        .andExpect(status().isBadRequest());
    allergens(token, "category", "DRUG", "q", "pen").andExpect(status().isBadRequest());
    perform(MockMvcRequestBuilders.get("/v1/allergens?category=FOOD&q=milk"))
        .andExpect(status().isUnauthorized());
  }

  // ── Saving and reading ────────────────────────────────────────────────

  @Test
  @DisplayName("the worked example: one medicine group, one food, one typed allergy")
  void workedExample() throws Exception {
    var token = token(SUBHASHREE);

    var saved =
        put(
            SUBHASHREE_PATIENT,
            token,
            Map.of(
                "hasAllergies", "YES",
                "allergies",
                    List.of(
                        Map.of("allergenId", PENICILLINS),
                        Map.of("allergenId", LACTOSE),
                        Map.of("category", "OTHER", "freeText", "  Perfume ")),
                "conditions", "Diabetes, high blood pressure",
                "pregnancy", "NO"));
    saved.andExpect(status().isOk());

    var profile = body(saved);
    assertThat(profile.get("answered").asBoolean()).isTrue();
    assertThat(profile.get("hasAllergies").asText()).isEqualTo("YES");
    assertThat(chips(profile))
        .containsExactlyInAnyOrder(
            "Penicillins/DRUG_CLASS/PATIENT_REPORTED",
            "Lactose/FOOD/PATIENT_REPORTED",
            "Perfume/OTHER/PATIENT_REPORTED");
    assertThat(profile.get("conditions").get(0).get("description").asText())
        .isEqualTo("Diabetes, high blood pressure");
    assertThat(profile.get("pregnancyAsked").asBoolean()).isTrue();
    assertThat(profile.get("pregnancy").asText()).isEqualTo("NO");
    assertThat(profile.get("canEdit").asBoolean()).isTrue();

    var rows =
        jdbc.sql(
                "SELECT coalesce(free_text, allergen_id::text) || '/' || kind || '/' || reported_by"
                    + " FROM patient.allergy WHERE patient_id = ?::uuid AND removed_at IS NULL")
            .param(SUBHASHREE_PATIENT)
            .query(String.class)
            .list();
    assertThat(rows)
        .containsExactlyInAnyOrder(
            PENICILLINS + "/drug_class/" + SUBHASHREE_ACCOUNT,
            LACTOSE + "/food/" + SUBHASHREE_ACCOUNT,
            "Perfume/other/" + SUBHASHREE_ACCOUNT);
    assertThat(
            jdbc.sql(
                    "SELECT has_allergies || '/' || declared_by FROM patient.allergy_declaration"
                        + " WHERE patient_id = ?::uuid")
                .param(SUBHASHREE_PATIENT)
                .query(String.class)
                .single())
        .isEqualTo("yes/" + SUBHASHREE_ACCOUNT);

    var read = getAs("/v1/patients/" + SUBHASHREE_PATIENT + "/health-profile", token);
    read.andExpect(status().isOk());
    assertThat(body(read)).isEqualTo(profile);
  }

  @Test
  @DisplayName(
      "a family member with ORDER may answer; checked allergies stay and who answered is kept")
  void familyMemberWithOrder() throws Exception {
    var rajesh = token(RAJESH);

    var saved =
        put(
            SUNITA_PATIENT,
            rajesh,
            Map.of("hasAllergies", "YES", "allergies", List.of(Map.of("allergenId", LACTOSE))));
    saved.andExpect(status().isOk());

    assertThat(chips(body(saved)))
        .as("the pharmacist-checked penicillin allergy is not removed by leaving it out")
        .containsExactlyInAnyOrder(
            "Penicillins/DRUG_CLASS/PHARMACIST_VERIFIED", "Lactose/FOOD/PATIENT_REPORTED");
    assertThat(
            jdbc.sql(
                    "SELECT reported_by::text FROM patient.allergy"
                        + " WHERE patient_id = ?::uuid AND allergen_id = ?::uuid")
                .params(SUNITA_PATIENT, LACTOSE)
                .query(String.class)
                .single())
        .isEqualTo(RAJESH_ACCOUNT);
    assertThat(body(saved).get("conditions"))
        .as("checked conditions stay when the box is left empty")
        .hasSize(2);

    var sunitaView =
        body(getAs("/v1/patients/" + SUNITA_PATIENT + "/health-profile", token(SUNITA)));
    assertThat(chips(sunitaView)).hasSize(2);
  }

  @Test
  @DisplayName("saving again replaces unchecked answers, merges duplicates and keeps the history")
  void resave() throws Exception {
    var token = token(SUBHASHREE);
    var first =
        body(
            put(
                SUBHASHREE_PATIENT,
                token,
                Map.of(
                    "hasAllergies", "YES",
                    "allergies",
                        List.of(
                            Map.of("allergenId", LACTOSE),
                            Map.of("category", "OTHER", "freeText", "Perfume")),
                    "conditions", "Thyroid")));
    var lactoseId = idOf(first, "Lactose");

    var second =
        body(
            put(
                SUBHASHREE_PATIENT,
                token,
                Map.of(
                    "hasAllergies", "YES",
                    "allergies",
                        List.of(
                            Map.of("allergenId", LACTOSE),
                            Map.of("allergenId", LACTOSE),
                            Map.of("category", "OTHER", "freeText", "perfume"),
                            Map.of("category", "MEDICINE", "freeText", "Some cough syrup")),
                    "conditions", "Thyroid")));
    assertThat(chips(second))
        .containsExactlyInAnyOrder(
            "Lactose/FOOD/PATIENT_REPORTED",
            "Perfume/OTHER/PATIENT_REPORTED",
            "Some cough syrup/DRUG/PATIENT_REPORTED");
    assertThat(idOf(second, "Lactose")).as("unchanged entries keep their row").isEqualTo(lactoseId);
    assertThat(second.get("conditions").get(0).get("id"))
        .isEqualTo(first.get("conditions").get(0).get("id"));

    var none = body(put(SUBHASHREE_PATIENT, token, Map.of("hasAllergies", "NO")));
    assertThat(none.get("hasAllergies").asText()).isEqualTo("NO");
    assertThat(none.get("allergies")).isEmpty();
    assertThat(none.get("conditions")).isEmpty();
    assertThat(
            jdbc.sql(
                    "SELECT count(*) FROM patient.allergy"
                        + " WHERE patient_id = ?::uuid AND removed_at IS NOT NULL")
                .param(SUBHASHREE_PATIENT)
                .query(Long.class)
                .single())
        .as("removed, not deleted")
        .isEqualTo(3);
  }

  @Test
  @DisplayName("pregnancy is asked only of women aged 18 and over; a change keeps the history")
  void pregnancy() throws Exception {
    put(RAJESH_PATIENT, token(RAJESH), Map.of("hasAllergies", "NO", "pregnancy", "NO"))
        .andExpect(status().isBadRequest());

    var priya = token(PRIYA);
    put(ANANYA_PATIENT, priya, Map.of("hasAllergies", "NO", "pregnancy", "NO"))
        .andExpect(status().isBadRequest());
    var ananya = body(getAs("/v1/patients/" + ANANYA_PATIENT + "/health-profile", priya));
    assertThat(ananya.get("pregnancyAsked").asBoolean()).isFalse();
    assertThat(ananya.get("hasAllergies").asText()).as("sample answer").isEqualTo("YES");

    var token = token(SUBHASHREE);
    put(SUBHASHREE_PATIENT, token, Map.of("hasAllergies", "NO", "pregnancy", "YES"))
        .andExpect(status().isOk());
    put(SUBHASHREE_PATIENT, token, Map.of("hasAllergies", "NO", "pregnancy", "YES"))
        .andExpect(status().isOk());
    var changed =
        body(put(SUBHASHREE_PATIENT, token, Map.of("hasAllergies", "NO", "pregnancy", "NO")));
    assertThat(changed.get("pregnancy").asText()).isEqualTo("NO");
    var kept = body(put(SUBHASHREE_PATIENT, token, Map.of("hasAllergies", "NO")));
    assertThat(kept.get("pregnancy").asText())
        .as("no answer keeps the earlier one")
        .isEqualTo("NO");

    assertThat(
            jdbc.sql(
                    "SELECT status || '/' || (superseded_at IS NULL) FROM patient.pregnancy_status"
                        + " WHERE patient_id = ?::uuid ORDER BY declared_at, superseded_at NULLS LAST")
                .param(SUBHASHREE_PATIENT)
                .query(String.class)
                .list())
        .containsExactly("yes/false", "no/true");
  }

  @Test
  @DisplayName("only linked logins see the answers; bad requests are refused")
  void accessAndValidation() throws Exception {
    var priya = token(PRIYA);
    getAs("/v1/patients/" + SUNITA_PATIENT + "/health-profile", priya)
        .andExpect(status().isNotFound());
    put(SUNITA_PATIENT, priya, Map.of("hasAllergies", "NO")).andExpect(status().isNotFound());

    var token = token(SUBHASHREE);
    put(
            SUBHASHREE_PATIENT,
            token,
            Map.of(
                "hasAllergies",
                "YES",
                "allergies",
                List.of(Map.of("allergenId", "a0000000-0000-4000-8000-000000009999"))))
        .andExpect(status().isBadRequest());
    put(
            SUBHASHREE_PATIENT,
            token,
            Map.of("hasAllergies", "NO", "allergies", List.of(Map.of("allergenId", LACTOSE))))
        .andExpect(status().isBadRequest());
    put(
            SUBHASHREE_PATIENT,
            token,
            Map.of(
                "hasAllergies",
                "YES",
                "allergies",
                List.of(Map.of("allergenId", LACTOSE, "category", "FOOD", "freeText", "milk"))))
        .andExpect(status().isBadRequest());
    put(
            SUBHASHREE_PATIENT,
            token,
            Map.of(
                "hasAllergies",
                "YES",
                "allergies",
                List.of(Map.of("category", "OTHER", "freeText", "   "))))
        .andExpect(status().isBadRequest());
    put(SUBHASHREE_PATIENT, token, Map.of("allergies", List.of()))
        .andExpect(status().isBadRequest());
    put(SUBHASHREE_PATIENT, token, Map.of("hasAllergies", "NO", "conditions", "x".repeat(501)))
        .andExpect(status().isBadRequest());

    assertThat(
            jdbc.sql(
                    "SELECT has_allergies FROM patient.allergy_declaration WHERE patient_id = ?::uuid")
                .param(SUBHASHREE_PATIENT)
                .query(String.class)
                .single())
        .as("nothing was saved")
        .isEqualTo("no");
  }

  // ── Helpers ───────────────────────────────────────────────────────────

  private String token(String mobile) {
    return signInConsumer(mobile).get("accessToken").asText();
  }

  private ResultActions allergens(String token, String... params) {
    var request =
        MockMvcRequestBuilders.get("/v1/allergens")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    for (var i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    return perform(request);
  }

  private ResultActions put(String patientId, String token, Object body)
      throws JsonProcessingException {
    return perform(
        MockMvcRequestBuilders.put("/v1/patients/" + patientId + "/health-profile")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private static List<String> names(JsonNode suggestions) {
    var names = new ArrayList<String>();
    suggestions.forEach(s -> names.add(s.get("name").asText()));
    return names;
  }

  private static List<String> chips(JsonNode profile) {
    var chips = new ArrayList<String>();
    profile
        .get("allergies")
        .forEach(
            a ->
                chips.add(
                    a.get("name").asText()
                        + "/"
                        + a.get("kind").asText()
                        + "/"
                        + a.get("verification").asText()));
    return chips;
  }

  private static String idOf(JsonNode profile, String name) {
    for (var allergy : profile.get("allergies")) {
      if (allergy.get("name").asText().equals(name)) {
        return allergy.get("id").asText();
      }
    }
    throw new AssertionError("no allergy " + name);
  }
}
