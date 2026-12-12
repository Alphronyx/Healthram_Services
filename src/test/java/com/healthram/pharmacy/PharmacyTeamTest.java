/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.pharmacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.support.SecurityIntegrationTest;

/**
 * "My team" in the pharmacy portal, with Jagannath Medical Stores: Manoj (owner), Laxmi
 * (pharmacist), Ravi (counter staff); Kalinga Pharmacy is another pharmacy.
 */
class PharmacyTeamTest extends SecurityIntegrationTest {

  private static final String JAGANNATH = "f0000000-0000-4000-8000-000000000001";
  private static final String KALINGA = "f0000000-0000-4000-8000-000000000002";
  private static final String TEAM = "/v1/pharmacies/" + JAGANNATH + "/team";
  private static final String MANOJ = "manoj@jagannathmedical.in";
  private static final String MANOJ_ID = "e0000000-0000-4000-8000-000000000002";
  private static final String LAXMI = "laxmi@jagannathmedical.in";
  private static final String RAVI = "ravi@jagannathmedical.in";
  private static final String RAVI_ID = "e0000000-0000-4000-8000-000000000004";
  private static final String SANJAY = "sanjay.mishra@healthram.in";
  private static final String NEW_EMAIL = "amit@jagannathmedical.in";

  private static Map<String, Object> member(String position) {
    var request = new HashMap<String, Object>();
    request.put("position", position);
    request.put("fullName", "Amit Jena");
    request.put("email", NEW_EMAIL);
    request.put("mobileNumber", "9437100009");
    return request;
  }

  @Test
  @DisplayName("the owner sees the team")
  void listTeam() throws Exception {
    getAs(TEAM, staffToken(MANOJ))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(3))
        .andExpect(
            jsonPath("$[?(@.email == '" + LAXMI + "')].registration.registrationNo")
                .value("OSPC-20981"));
  }

  @Test
  @DisplayName("the owner adds counter staff, who joins through the invitation")
  void addCounterStaff() throws Exception {
    post(TEAM, staffToken(MANOJ), member("COUNTER"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.position").value("COUNTER"))
        .andExpect(jsonPath("$.accountStatus").value("PENDING"))
        .andExpect(jsonPath("$.invitationPending").value(true));

    var tokens = completeInvitation(NEW_EMAIL, "Counter-Desk-Pass-2026!");
    assertThat(jwtClaims(tokens.get("accessToken").asText()).get("roles").toString())
        .contains("pharmacy_staff@" + JAGANNATH);
  }

  @Test
  @DisplayName("a pharmacist needs a registration, which is kept with the person")
  void addPharmacist() throws Exception {
    var owner = staffToken(MANOJ);
    post(TEAM, owner, member("PHARMACIST"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRSTF007"));

    var request = member("PHARMACIST");
    request.put(
        "registration",
        Map.of(
            "council", "Odisha State Pharmacy Council",
            "registrationNo", "OSPC-55555",
            "registrationExpiry", "2029-06-30"));
    post(TEAM, owner, request)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.registration.registrationNo").value("OSPC-55555"));
  }

  @Test
  @DisplayName("an owner position cannot be added through the team screen")
  void noSecondOwner() throws Exception {
    post(TEAM, staffToken(MANOJ), member("OWNER")).andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("removing a member signs them out and disables an account left without roles")
  void removeMember() throws Exception {
    var ravi = staffToken(RAVI);
    deleteAs(TEAM + "/" + RAVI_ID, staffToken(MANOJ)).andExpect(status().isNoContent());

    getAs("/v1/me", ravi).andExpect(status().isUnauthorized());
    assertThat(
            jdbc.sql("SELECT status FROM identity.user_account WHERE id = ?::uuid")
                .param(RAVI_ID)
                .query(String.class)
                .single())
        .isEqualTo("disabled");
    assertThat(
            jdbc.sql(
                    "SELECT is_active FROM pharmacy.staff"
                        + " WHERE pharmacy_id = ?::uuid AND user_id = ?::uuid")
                .param(JAGANNATH)
                .param(RAVI_ID)
                .query(Boolean.class)
                .single())
        .isFalse();
  }

  @Test
  @DisplayName("the owner cannot remove themselves or another owner")
  void ownerStays() throws Exception {
    deleteAs(TEAM + "/" + MANOJ_ID, staffToken(MANOJ)).andExpect(status().isForbidden());
    deleteAs(TEAM + "/" + MANOJ_ID, staffToken(SANJAY))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRSTF002"));
  }

  @Test
  @DisplayName("the owner of one pharmacy cannot manage another, nor can its other staff")
  void scopedToPharmacy() throws Exception {
    getAs("/v1/pharmacies/" + KALINGA + "/team", staffToken(MANOJ))
        .andExpect(status().isForbidden());
    getAs(TEAM, staffToken(LAXMI)).andExpect(status().isForbidden());
    post(TEAM, staffToken(LAXMI), member("COUNTER")).andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("an administrator can manage any pharmacy's team")
  void administrator() throws Exception {
    getAs("/v1/pharmacies/" + KALINGA + "/team", staffToken(SANJAY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1));
  }

  @Test
  @DisplayName("a suspended pharmacy's team cannot change")
  void suspended() throws Exception {
    jdbc.sql("UPDATE pharmacy.pharmacy SET status = 'suspended' WHERE id = ?::uuid")
        .param(JAGANNATH)
        .update();
    post(TEAM, staffToken(SANJAY), member("COUNTER"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRSTF005"));
  }

  @Test
  @DisplayName("ops creates a pharmacy application with its owner, who is invited")
  void application() throws Exception {
    var request = new HashMap<String, Object>();
    request.put("pharmacyName", "Puri Health Pharmacy");
    request.put("addressLine", "Grand Road");
    request.put("city", "Bhubaneswar");
    request.put("state", "Odisha");
    request.put("pincode", "751024");
    request.put("ownerName", "Sasmita Rout");
    request.put("ownerEmail", "sasmita@purihealth.in");
    request.put("ownerMobileNumber", "9437500001");
    var ops = staffToken("deepak.rath@healthram.in");

    post("/v1/admin/pharmacies", ops, request)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("APPLIED"))
        .andExpect(jsonPath("$.owner.position").value("OWNER"))
        .andExpect(jsonPath("$.owner.accountStatus").value("PENDING"));
    assertThat(invitations.sentCount("sasmita@purihealth.in")).isEqualTo(1);

    request.put("pincode", "760001");
    request.put("ownerEmail", "other@purihealth.in");
    request.put("ownerMobileNumber", "9437500002");
    post("/v1/admin/pharmacies", ops, request)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRSTF006"));

    post("/v1/admin/pharmacies", staffToken(MANOJ), request).andExpect(status().isForbidden());
  }
}
