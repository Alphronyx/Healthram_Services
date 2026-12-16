/* Copyright (C) 2026 HealthRam â€“ All rights reserved. */
package com.healthram.patient;

import static com.healthram.support.SignUpRequests.address;
import static com.healthram.support.SignUpRequests.adultDob;
import static com.healthram.support.SignUpRequests.selfRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.domain.patient.service.AddressService;
import com.healthram.support.SecurityIntegrationTest;

/** Screen 5.3 Saved addresses: list, add, edit, make default and remove. */
class SavedAddressesTest extends SecurityIntegrationTest {

  private static final String NEW_NUMBER = "9876543210";
  private static final String SERVED = "751001";

  private String token;
  private String patientId;

  @BeforeEach
  void signUp() throws Exception {
    token = signInConsumer(NEW_NUMBER).get("accessToken").asText();
    var created =
        post("/v1/enrollment/self", token, selfRequest(adultDob(), SERVED, null))
            .andExpect(status().isCreated());
    patientId = body(created).at("/patient/patientId").asText();
  }

  @Test
  @DisplayName("the sign-up address is the only one, and the default")
  void signUpAddress() throws Exception {
    var list = list();
    assertThat(list).hasSize(1);
    assertThat(list.get(0).get("isDefault").asBoolean()).isTrue();
    assertThat(list.get(0).get("label").asText()).isEqualTo("HOME");
  }

  @Test
  @DisplayName("a new address keeps its own name and recipient and is not the default")
  void add() throws Exception {
    var added = add(relativesHouse());

    assertThat(added.get("label").asText()).isEqualTo("OTHER");
    assertThat(added.get("labelName").asText()).isEqualTo("Ravi (son)");
    assertThat(added.get("recipientName").asText()).isEqualTo("Ravi Das");
    assertThat(added.get("recipientMobile").asText()).doesNotContain("9437000010");
    assertThat(added.get("isDefault").asBoolean()).isFalse();
    assertThat(list().get(0).get("isDefault").asBoolean()).isTrue();
  }

  @Test
  @DisplayName("an address with no recipient goes to the patient")
  void defaultRecipient() throws Exception {
    var home = list().get(0);
    var added = add(address(SERVED, null));
    assertThat(added.get("recipientName").asText()).isEqualTo(home.get("recipientName").asText());
    assertThat(added.get("recipientMobile").asText())
        .isEqualTo(home.get("recipientMobile").asText());
  }

  @Test
  @DisplayName("make default moves the default, and the old one can then be removed")
  void makeDefault() throws Exception {
    var oldDefault = list().get(0).get("addressId").asText();
    var added = add(relativesHouse()).get("addressId").asText();

    var after = body(expectOk(post(path() + "/" + added + "/make-default", token, null)));

    assertThat(after.get(0).get("addressId").asText()).isEqualTo(added);
    assertThat(after.get(0).get("isDefault").asBoolean()).isTrue();
    assertThat(after.get(1).get("isDefault").asBoolean()).isFalse();
    deleteAs(path() + "/" + oldDefault, token).andExpect(status().isNoContent());
    assertThat(list()).hasSize(1);
    assertThat(
            jdbc.sql("SELECT count(*) FROM patient.address WHERE id = :id::uuid")
                .param("id", oldDefault)
                .query(Long.class)
                .single())
        .as("kept for past orders")
        .isEqualTo(1);
  }

  @Test
  @DisplayName("the default address cannot be removed")
  void defaultNotRemovable() throws Exception {
    var home = list().get(0).get("addressId").asText();
    deleteAs(path() + "/" + home, token)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRPAT007"));
  }

  @Test
  @DisplayName("editing changes the address and keeps the number")
  void edit() throws Exception {
    var added = add(relativesHouse());
    var changes = relativesHouse();
    changes.remove("recipientMobile");
    changes.put("line1", "Flat 402, Prestige Shantiniketan");

    var edited =
        body(expectOk(putAs(path() + "/" + added.get("addressId").asText(), token, changes)));

    assertThat(edited.get("line1").asText()).isEqualTo("Flat 402, Prestige Shantiniketan");
    assertThat(edited.get("recipientMobile").asText())
        .isEqualTo(added.get("recipientMobile").asText());
  }

  @Test
  @DisplayName("an unknown PIN code needs the state")
  void stateRequired() throws Exception {
    post(path(), token, address("751003", null))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRPAT005"));
  }

  @Test
  @DisplayName("no more than the limit")
  void limit() throws Exception {
    for (var i = 1; i < AddressService.MAX_ADDRESSES; i++) {
      add(address(SERVED, null));
    }
    post(path(), token, address(SERVED, null))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRPAT008"));
  }

  @Test
  @DisplayName("another account cannot see or change the addresses")
  void otherAccount() throws Exception {
    var other = signInConsumer("9876543299").get("accessToken").asText();
    getAs(path(), other).andExpect(status().isNotFound());
    post(path(), other, address(SERVED, null)).andExpect(status().isNotFound());
  }

  private String path() {
    return "/v1/patients/" + patientId + "/addresses";
  }

  private JsonNode list() throws Exception {
    return body(expectOk(getAs(path(), token)));
  }

  private JsonNode add(Map<String, Object> address) throws Exception {
    return body(post(path(), token, address).andExpect(status().isCreated()));
  }

  private static Map<String, Object> relativesHouse() {
    var address = address(SERVED, null);
    address.put("label", "OTHER");
    address.put("labelName", "Ravi (son)");
    address.put("recipientName", "Ravi Das");
    address.put("recipientMobile", "9437000010");
    return address;
  }
}
