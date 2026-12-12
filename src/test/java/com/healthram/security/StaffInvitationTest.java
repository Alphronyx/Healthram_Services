/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.support.SecurityIntegrationTest;

/** The invitation link new staff use to set their password. */
class StaffInvitationTest extends SecurityIntegrationTest {

  private static final String ACCEPT = "/v1/auth/staff/invitation/accept";
  private static final String EMAIL = "rina.das@healthram.in";
  private static final String PASSWORD = "Rina-Strong-Pass-2026!";

  private String adminToken;

  @BeforeEach
  void invite() throws Exception {
    adminToken = staffToken("sanjay.mishra@healthram.in");
    post(
            "/v1/admin/staff",
            adminToken,
            Map.of("fullName", "Rina Das", "email", EMAIL, "roles", List.of("FINANCE")))
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("the link is stored only as a hash")
  void tokenNotStored() {
    assertThat(redisDump()).doesNotContain(invitations.lastToken(EMAIL));
  }

  @Test
  @DisplayName("the link works once")
  void singleUse() throws Exception {
    var token = invitations.lastToken(EMAIL);
    expectOk(post(ACCEPT, Map.of("token", token, "password", PASSWORD)));
    post(ACCEPT, Map.of("token", token, "password", PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRSTF004"));
  }

  @Test
  @DisplayName("a weak password is refused and the link keeps working")
  void weakPassword() throws Exception {
    var token = invitations.lastToken(EMAIL);
    post(ACCEPT, Map.of("token", token, "password", "short"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH011"));
    expectOk(post(ACCEPT, Map.of("token", token, "password", PASSWORD)));
  }

  @Test
  @DisplayName("an unknown or expired link is refused")
  void expired() throws Exception {
    post(ACCEPT, Map.of("token", "not-a-real-token", "password", PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRSTF004"));

    var token = invitations.lastToken(EMAIL);
    redis.keys("auth:invite:*").forEach(key -> redis.expire(key, Duration.ofMillis(1)));
    Thread.sleep(50);
    post(ACCEPT, Map.of("token", token, "password", PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRSTF004"));
  }

  @Test
  @DisplayName("a resent link replaces the old one")
  void resend() throws Exception {
    var first = invitations.lastToken(EMAIL);
    var id =
        body(getAs("/v1/admin/staff?q=rina", adminToken)).get("items").get(0).get("id").asText();
    expectOk(post("/v1/admin/staff/" + id + "/invitation", adminToken, null));
    var second = invitations.lastToken(EMAIL);
    assertThat(second).isNotEqualTo(first);

    post(ACCEPT, Map.of("token", first, "password", PASSWORD)).andExpect(status().isBadRequest());
    expectOk(post(ACCEPT, Map.of("token", second, "password", PASSWORD)));
  }

  @Test
  @DisplayName("a disabled account's link stops working")
  void disabled() throws Exception {
    var token = invitations.lastToken(EMAIL);
    var id =
        body(getAs("/v1/admin/staff?q=rina", adminToken)).get("items").get(0).get("id").asText();
    expectOk(post("/v1/admin/staff/" + id + "/disable", adminToken, Map.of("reason", "test")));
    post(ACCEPT, Map.of("token", token, "password", PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRSTF004"));
  }
}
