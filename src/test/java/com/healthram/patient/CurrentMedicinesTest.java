/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.HashMap;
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

/** Screen 1.11: medicine suggestions, and saving and reading a patient's current medicines. */
class CurrentMedicinesTest extends SecurityIntegrationTest {

  private static final String SUNITA = "9437000001";
  private static final String RAJESH = "9437000002";
  private static final String PRIYA = "9437000003";
  private static final String SUBHASHREE = "9437000004";

  private static final String RAJESH_ACCOUNT = "c0000000-0000-4000-8000-000000000002";
  private static final String SUBHASHREE_ACCOUNT = "c0000000-0000-4000-8000-000000000004";

  /** Sunita takes Amaryl 1 (sample data); Rajesh is linked as her son with VIEW and ORDER. */
  private static final String SUNITA_PATIENT = "b0000000-0000-4000-8000-000000000001";

  private static final String SUBHASHREE_PATIENT = "b0000000-0000-4000-8000-000000000006";

  private static final String GLYCOMET = "9a000000-0000-4000-8000-000000000001";
  private static final String TELMA = "9a000000-0000-4000-8000-000000000002";
  private static final String AMARYL = "9a000000-0000-4000-8000-000000000009";

  // ── Medicine suggestions ──────────────────────────────────────────────

  @Test
  @DisplayName("suggestions match brand, other and generic names, ignoring case and punctuation")
  void suggestions() throws Exception {
    var token = token(SUBHASHREE);

    var glyco = medicines(token, "q", "glyco");
    glyco
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, private"));
    var first = body(glyco).get(0);
    assertThat(first.get("id").asText()).isEqualTo(GLYCOMET);
    assertThat(first.get("name").asText()).isEqualTo("Glycomet 500 mg tablet");
    assertThat(first.get("dosageFormName").asText()).isEqualTo("Tablet");
    assertThat(first.get("strength").asText()).isEqualTo("500 mg");
    assertThat(first.get("ingredients").get(0).asText()).isEqualTo("Metformin");
    assertThat(first.get("prescriptionRequired").asBoolean()).isTrue();

    assertThat(names(body(medicines(token, "q", "TELMA-40"))))
        .as("punctuation and case are ignored")
        .containsExactly("Telma 40 mg tablet");
    assertThat(names(body(medicines(token, "q", "aspirin"))))
        .as("another name finds the brand")
        .containsExactly("Ecosprin 75 mg tablet");
    assertThat(names(body(medicines(token, "q", "acetylsalicylic"))))
        .as("the generic name finds the brand")
        .containsExactly("Ecosprin 75 mg tablet");
    assertThat(names(body(medicines(token, "q", "Metformin"))))
        .as("an other name starting with the text is found")
        .containsExactly("Glycomet 500 mg tablet");
    assertThat(names(body(medicines(token, "q", "xyzq")))).isEmpty();
  }

  @Test
  @DisplayName("suggestions refuse short text and bad limits, and need a sign-in")
  void suggestionLimits() throws Exception {
    var token = token(SUBHASHREE);
    medicines(token, "q", "g").andExpect(status().isBadRequest());
    medicines(token, "q", "g - ").andExpect(status().isBadRequest());
    medicines(token, "q", "glyco", "limit", "21").andExpect(status().isBadRequest());
    medicines(token, "q", "x".repeat(61)).andExpect(status().isBadRequest());
    perform(MockMvcRequestBuilders.get("/v1/medicines").param("q", "glyco"))
        .andExpect(status().isUnauthorized());
  }

  // ── Saving and reading ────────────────────────────────────────────────

  @Test
  @DisplayName("the worked example: two catalogue medicines and one typed name")
  void workedExample() throws Exception {
    var token = token(SUBHASHREE);

    var saved =
        put(
            SUBHASHREE_PATIENT,
            token,
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(
                    medicine(GLYCOMET, null, true, false, true, "AFTER_FOOD", null),
                    medicine(TELMA, null, false, false, true, null, "0.5"),
                    medicine(null, "  Thyronorm   50 ", true, false, false, "BEFORE_FOOD", "1"))));
    saved.andExpect(status().isOk());

    var answers = body(saved);
    assertThat(answers.get("answered").asBoolean()).isTrue();
    assertThat(answers.get("takesMedicines").asBoolean()).isTrue();
    assertThat(answers.get("canEdit").asBoolean()).isTrue();
    assertThat(lines(answers))
        .containsExactlyInAnyOrder(
            "Glycomet 500 mg tablet/1-0-1/AFTER_FOOD/Tablet",
            "Telma 40 mg tablet/0-0-0.5/null/Tablet",
            "Thyronorm 50/1-0-0/BEFORE_FOOD/null");
    answers
        .get("medicines")
        .forEach(
            m -> {
              assertThat(m.get("verification").asText()).isEqualTo("PATIENT_REPORTED");
              assertThat(m.get("source").asText()).isEqualTo("TYPED");
              assertThat(m.get("addedByYou").asBoolean()).isTrue();
            });

    assertThat(
            jdbc.sql(
                    "SELECT coalesce(name_written, medicine_id::text) || '/' || dose_quantity"
                        + " || '/' || added_by FROM patient.self_reported_medicine"
                        + " WHERE patient_id = ?::uuid AND removed_at IS NULL")
                .param(SUBHASHREE_PATIENT)
                .query(String.class)
                .list())
        .containsExactlyInAnyOrder(
            GLYCOMET + "/1.00/" + SUBHASHREE_ACCOUNT,
            TELMA + "/0.50/" + SUBHASHREE_ACCOUNT,
            "Thyronorm 50/1.00/" + SUBHASHREE_ACCOUNT);
    assertThat(
            jdbc.sql(
                    "SELECT takes_medicines || '/' || declared_by FROM patient.medicine_declaration"
                        + " WHERE patient_id = ?::uuid")
                .param(SUBHASHREE_PATIENT)
                .query(String.class)
                .single())
        .isEqualTo("true/" + SUBHASHREE_ACCOUNT);

    var read = getAs("/v1/patients/" + SUBHASHREE_PATIENT + "/current-medicines", token);
    read.andExpect(status().isOk());
    assertThat(body(read)).isEqualTo(answers);
  }

  @Test
  @DisplayName("saving again keeps unchanged rows, replaces changed ones and keeps the history")
  void resave() throws Exception {
    var token = token(SUBHASHREE);
    var first =
        body(
            put(
                SUBHASHREE_PATIENT,
                token,
                Map.of(
                    "takesMedicines",
                    true,
                    "medicines",
                    List.of(
                        medicine(GLYCOMET, null, true, false, true, "AFTER_FOOD", "1"),
                        medicine(null, "Thyronorm 50", true, false, false, null, null)))));

    var second =
        body(
            put(
                SUBHASHREE_PATIENT,
                token,
                Map.of(
                    "takesMedicines",
                    true,
                    "medicines",
                    List.of(
                        medicine(GLYCOMET, null, true, false, true, "AFTER_FOOD", "1.00"),
                        medicine(GLYCOMET, null, true, true, true, null, null),
                        medicine(null, "thyronorm  50", true, false, true, null, null)))));
    assertThat(idOf(second, "Glycomet 500 mg tablet"))
        .as("an unchanged medicine keeps its row; 1 and 1.00 are the same amount")
        .isEqualTo(idOf(first, "Glycomet 500 mg tablet"));
    assertThat(lines(second))
        .as("the duplicate is dropped; the typed name matches ignoring case and spacing")
        .containsExactlyInAnyOrder(
            "Glycomet 500 mg tablet/1-0-1/AFTER_FOOD/Tablet", "thyronorm 50/1-0-1/null/null");
    assertThat(idOf(second, "thyronorm 50"))
        .as("a changed medicine is a new row")
        .isNotEqualTo(idOf(first, "Thyronorm 50"));

    var none = body(put(SUBHASHREE_PATIENT, token, Map.of("takesMedicines", false)));
    assertThat(none.get("takesMedicines").asBoolean()).isFalse();
    assertThat(none.get("medicines")).isEmpty();
    assertThat(
            jdbc.sql(
                    "SELECT count(*) FROM patient.self_reported_medicine"
                        + " WHERE patient_id = ?::uuid AND removed_at IS NOT NULL")
                .param(SUBHASHREE_PATIENT)
                .query(Long.class)
                .single())
        .as("removed, not deleted")
        .isEqualTo(3);
  }

  @Test
  @DisplayName("a family member with ORDER may answer; a checked medicine is never changed")
  void familyMemberAndCheckedMedicine() throws Exception {
    jdbc.sql(
            "UPDATE patient.self_reported_medicine SET verification = 'pharmacist_verified',"
                + " verified_at = now(), verified_by = 'e0000000-0000-4000-8000-000000000001'"
                + " WHERE patient_id = ?::uuid")
        .param(SUNITA_PATIENT)
        .update();
    var rajesh = token(RAJESH);

    var saved =
        put(
            SUNITA_PATIENT,
            rajesh,
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(
                    medicine(AMARYL, null, false, false, true, "AFTER_FOOD", "2"),
                    medicine(TELMA, null, true, false, false, null, null))));
    saved.andExpect(status().isOk());

    var answers = body(saved);
    assertThat(lines(answers))
        .as("the checked Amaryl keeps the pharmacist's details")
        .containsExactlyInAnyOrder(
            "Amaryl 1 mg tablet/1-0-0/BEFORE_FOOD/Tablet", "Telma 40 mg tablet/1-0-0/null/Tablet");
    for (var m : answers.get("medicines")) {
      var amaryl = m.path("medicineId").asText().equals(AMARYL);
      assertThat(m.get("addedByYou").asBoolean()).isEqualTo(!amaryl);
      assertThat(m.get("verification").asText())
          .isEqualTo(amaryl ? "PHARMACIST_VERIFIED" : "PATIENT_REPORTED");
    }
    assertThat(
            jdbc.sql(
                    "SELECT added_by::text FROM patient.self_reported_medicine"
                        + " WHERE patient_id = ?::uuid AND medicine_id = ?::uuid")
                .params(SUNITA_PATIENT, TELMA)
                .query(String.class)
                .single())
        .isEqualTo(RAJESH_ACCOUNT);

    var sunita =
        body(getAs("/v1/patients/" + SUNITA_PATIENT + "/current-medicines", token(SUNITA)));
    assertThat(sunita.get("medicines")).hasSize(2);
    assertThat(sunita.get("medicines").get(1).get("addedByYou").asBoolean())
        .as("Rajesh added Telma, not Sunita")
        .isFalse();

    var withoutAnything = body(put(SUNITA_PATIENT, rajesh, Map.of("takesMedicines", false)));
    assertThat(lines(withoutAnything))
        .as("a checked medicine is not removed by answering no")
        .containsExactly("Amaryl 1 mg tablet/1-0-0/BEFORE_FOOD/Tablet");
  }

  @Test
  @DisplayName("only linked logins see the medicines; bad requests are refused")
  void accessAndValidation() throws Exception {
    var priya = token(PRIYA);
    getAs("/v1/patients/" + SUNITA_PATIENT + "/current-medicines", priya)
        .andExpect(status().isNotFound());
    put(SUNITA_PATIENT, priya, Map.of("takesMedicines", false)).andExpect(status().isNotFound());

    var token = token(SUBHASHREE);
    var skipped = body(getAs("/v1/patients/" + SUBHASHREE_PATIENT + "/current-medicines", token));
    assertThat(skipped.get("answered").asBoolean()).isFalse();
    assertThat(skipped.has("takesMedicines")).as("null fields are left out").isFalse();

    for (var bad :
        List.<Object>of(
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(
                    medicine(
                        "9a000000-0000-4000-8000-000000009999",
                        null,
                        true,
                        false,
                        false,
                        null,
                        null))),
            Map.of(
                "takesMedicines",
                false,
                "medicines",
                List.of(medicine(GLYCOMET, null, true, false, false, null, null))),
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(medicine(GLYCOMET, "Glycomet", true, false, false, null, null))),
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(medicine(null, " x ", true, false, false, null, null))),
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(medicine(GLYCOMET, null, true, false, false, null, "0.1"))),
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(medicine(GLYCOMET, null, true, false, false, null, "1.255"))),
            Map.of(
                "takesMedicines",
                true,
                "medicines",
                List.of(medicine(GLYCOMET, null, true, false, false, "WITH_FOOD", null))),
            Map.of("medicines", List.of()))) {
      put(SUBHASHREE_PATIENT, token, bad).andExpect(status().isBadRequest());
    }
    assertThat(
            jdbc.sql("SELECT count(*) FROM patient.medicine_declaration WHERE patient_id = ?::uuid")
                .param(SUBHASHREE_PATIENT)
                .query(Long.class)
                .single())
        .as("nothing was saved")
        .isZero();
  }

  // ── Helpers ───────────────────────────────────────────────────────────

  private String token(String mobile) {
    return signInConsumer(mobile).get("accessToken").asText();
  }

  private ResultActions medicines(String token, String... params) {
    var request =
        MockMvcRequestBuilders.get("/v1/medicines")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    for (var i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    return perform(request);
  }

  private ResultActions put(String patientId, String token, Object body)
      throws JsonProcessingException {
    return perform(
        MockMvcRequestBuilders.put("/v1/patients/" + patientId + "/current-medicines")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  /** One medicine as the app sends it; {@code null} values are left out. */
  private static Map<String, Object> medicine(
      String medicineId,
      String name,
      boolean morning,
      boolean afternoon,
      boolean night,
      String foodTiming,
      String doseQuantity) {
    var item = new HashMap<String, Object>();
    item.put("morning", morning);
    item.put("afternoon", afternoon);
    item.put("night", night);
    if (medicineId != null) {
      item.put("medicineId", medicineId);
    }
    if (name != null) {
      item.put("name", name);
    }
    if (foodTiming != null) {
      item.put("foodTiming", foodTiming);
    }
    if (doseQuantity != null) {
      item.put("doseQuantity", new java.math.BigDecimal(doseQuantity));
    }
    return item;
  }

  private static List<String> names(JsonNode suggestions) {
    var names = new ArrayList<String>();
    suggestions.forEach(s -> names.add(s.get("name").asText()));
    return names;
  }

  /** Each medicine as name/pattern/food timing/form. */
  private static List<String> lines(JsonNode answers) {
    var lines = new ArrayList<String>();
    answers
        .get("medicines")
        .forEach(
            m ->
                lines.add(
                    m.get("name").asText()
                        + "/"
                        + m.get("pattern").asText()
                        + "/"
                        + m.path("foodTiming").asText("null")
                        + "/"
                        + m.path("dosageForm").asText("null")));
    return lines;
  }

  private static String idOf(JsonNode answers, String name) {
    for (var medicine : answers.get("medicines")) {
      if (medicine.get("name").asText().equals(name)) {
        return medicine.get("id").asText();
      }
    }
    throw new AssertionError("no medicine " + name);
  }
}
