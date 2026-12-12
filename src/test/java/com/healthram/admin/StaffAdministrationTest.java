/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.support.SecurityIntegrationTest;
import com.healthram.support.TestDatabase;

/**
 * Users and roles in the admin console, with the sample personas: Sanjay (admin), Deepak (ops),
 * Meera (finance), Subhashree (HealthRam pharmacist).
 */
class StaffAdministrationTest extends SecurityIntegrationTest {

  private static final String STAFF = "/v1/admin/staff";
  private static final String SANJAY = "sanjay.mishra@healthram.in";
  private static final String SANJAY_ID = "e0000000-0000-4000-8000-000000000009";
  private static final String DEEPAK = "deepak.rath@healthram.in";
  private static final String MEERA = "meera.patnaik@healthram.in";
  private static final String MEERA_ID = "e0000000-0000-4000-8000-000000000007";
  private static final String NEW_EMAIL = "rina.das@healthram.in";
  private static final String NEW_PASSWORD = "Rina-Strong-Pass-2026!";

  private static Map<String, Object> newStaff(String email, List<String> roles) {
    var request = new HashMap<String, Object>();
    request.put("fullName", "Rina Das");
    request.put("email", email);
    request.put("roles", roles);
    return request;
  }

  private static Map<String, Object> registration(String number) {
    return Map.of(
        "council", "Odisha State Pharmacy Council",
        "registrationNo", number,
        "registrationExpiry", "2030-01-31");
  }

  @Test
  @DisplayName("admin creates staff; the invitation sets password and authenticator; then active")
  void createInviteActivate() throws Exception {
    var admin = staffToken(SANJAY);

    var created =
        body(
            post(STAFF, admin, newStaff(NEW_EMAIL, List.of("SUPPORT")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.roles[0].role").value("SUPPORT"))
                .andExpect(jsonPath("$.authenticatorEnrolled").value(false))
                .andExpect(jsonPath("$.invitationPending").value(true)));
    var id = created.get("id").asText();
    assertThat(invitations.last(NEW_EMAIL).reset()).isFalse();
    assertThat(auditLines()).anyMatch(l -> l.contains("ACCOUNT_CREATED"));

    var tokens = completeInvitation(NEW_EMAIL, NEW_PASSWORD);
    assertThat(jwtClaims(tokens.get("accessToken").asText()).get("roles").toString())
        .contains("support");

    getAs(STAFF + "/" + id, admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.authenticatorEnrolled").value(true))
        .andExpect(jsonPath("$.invitationPending").value(false));
  }

  @Test
  @DisplayName("a HealthRam pharmacist needs a council registration")
  void pharmacistNeedsRegistration() throws Exception {
    var admin = staffToken(SANJAY);
    post(STAFF, admin, newStaff(NEW_EMAIL, List.of("PHARMACIST")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRSTF007"));

    var request = newStaff(NEW_EMAIL, List.of("PHARMACIST"));
    request.put("registration", registration("OSPC-77001"));
    post(STAFF, admin, request)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.registration.registrationNo").value("OSPC-77001"));
  }

  @Test
  @DisplayName("an e-mail address already in use is refused")
  void duplicateEmail() throws Exception {
    post(STAFF, staffToken(SANJAY), newStaff(MEERA, List.of("SUPPORT")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRSTF001"));
  }

  @Test
  @DisplayName("admin and pharmacy roles cannot be granted here")
  void unmanageableRoles() throws Exception {
    var admin = staffToken(SANJAY);
    post(STAFF, admin, newStaff(NEW_EMAIL, List.of("ADMIN")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRSTF002"));
    post(STAFF + "/" + MEERA_ID + "/roles", admin, Map.of("role", "ADMIN"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRSTF002"));
    post(STAFF + "/" + MEERA_ID + "/roles", admin, Map.of("role", "PHARMACY_STAFF"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRSTF002"));
  }

  @Test
  @DisplayName("an administrator cannot change their own account")
  void noSelfManagement() throws Exception {
    var admin = staffToken(SANJAY);
    post(STAFF + "/" + SANJAY_ID + "/disable", admin, Map.of("reason", "test"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRSTF003"));
    post(STAFF + "/" + SANJAY_ID + "/roles", admin, Map.of("role", "OPS"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRSTF003"));
  }

  @Test
  @DisplayName("granting and revoking a role; revoking signs the person out")
  void grantAndRevoke() throws Exception {
    var admin = staffToken(SANJAY);
    var meera = staffToken(MEERA);

    post(STAFF + "/" + MEERA_ID + "/roles", admin, Map.of("role", "SUPPORT"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.roles.length()").value(2));

    deleteAs(STAFF + "/" + MEERA_ID + "/roles/SUPPORT", admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.roles.length()").value(1));
    getAs("/v1/me", meera).andExpect(status().isUnauthorized());

    deleteAs(STAFF + "/" + MEERA_ID + "/roles/SUPPORT", admin).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("disabling signs the person out and blocks sign-in; enabling restores it")
  void disableAndEnable() throws Exception {
    var admin = staffToken(SANJAY);
    var meera = staffToken(MEERA);

    post(STAFF + "/" + MEERA_ID + "/disable", admin, Map.of("reason", "Left the company"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DISABLED"));
    getAs("/v1/me", meera).andExpect(status().isUnauthorized());
    post("/v1/auth/staff/login", Map.of("email", MEERA, "password", TestDatabase.STAFF_PASSWORD))
        .andExpect(status().isForbidden());
    post(STAFF + "/" + MEERA_ID + "/disable", admin, Map.of("reason", "again"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRSTF008"));

    post(STAFF + "/" + MEERA_ID + "/enable", admin, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACTIVE"));
    signInStaff(MEERA);
  }

  @Test
  @DisplayName("resetting access removes password and authenticator and sends a new invitation")
  void resetAccess() throws Exception {
    var admin = staffToken(SANJAY);
    var meera = staffToken(MEERA);

    post(STAFF + "/" + MEERA_ID + "/reset-access", admin, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.authenticatorEnrolled").value(false))
        .andExpect(jsonPath("$.invitationPending").value(true));
    assertThat(invitations.last(MEERA).reset()).isTrue();
    getAs("/v1/me", meera).andExpect(status().isUnauthorized());
    post("/v1/auth/staff/login", Map.of("email", MEERA, "password", TestDatabase.STAFF_PASSWORD))
        .andExpect(status().isUnauthorized());

    completeInvitation(MEERA, "Meera-New-Pass-2026!");
  }

  @Test
  @DisplayName("lists staff with filters and pages")
  void list() throws Exception {
    var admin = staffToken(SANJAY);
    getAs(STAFF + "?role=OPS", admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalItems").value(1))
        .andExpect(jsonPath("$.items[0].email").value(DEEPAK));
    getAs(STAFF + "?pharmacyId=f0000000-0000-4000-8000-000000000001&size=2", admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalItems").value(3))
        .andExpect(jsonPath("$.items.length()").value(2))
        .andExpect(jsonPath("$.totalPages").value(2));
    getAs(STAFF + "?q=MEERA", admin).andExpect(jsonPath("$.items[0].email").value(MEERA));
  }

  @Test
  @DisplayName("only administrators manage staff")
  void onlyAdministrators() throws Exception {
    var ops = staffToken(DEEPAK);
    getAs(STAFF, ops).andExpect(status().isForbidden());
    post(STAFF, ops, newStaff(NEW_EMAIL, List.of("SUPPORT"))).andExpect(status().isForbidden());
    assertThat(invitations.sentCount(NEW_EMAIL)).isZero();
  }
}
