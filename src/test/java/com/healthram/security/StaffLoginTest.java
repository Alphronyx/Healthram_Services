/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.support.SecurityIntegrationTest;
import com.healthram.support.TestDatabase;

/**
 * Staff sign-in with the sample workforce accounts: e-mail and password, then the authenticator app
 * (TOTP), with first-time set-up for a pending account.
 */
class StaffLoginTest extends SecurityIntegrationTest {

  private static final String LOGIN = "/v1/auth/staff/login";
  private static final String PASSWORD = "/v1/auth/staff/password";

  /** Laxmi Behera, pharmacist at Jagannath Medical. */
  private static final String LAXMI = "laxmi@jagannathmedical.in";

  /** Meera Patnaik, finance; used for lock-out tests. */
  private static final String MEERA = "meera.patnaik@healthram.in";

  /** Pradeep Swain, owner of a pharmacy under review; pending, no authenticator yet. */
  private static final String PRADEEP = "pradeep@kalingapharmacy.in";

  @Test
  @DisplayName("password then authenticator code gives workforce tokens with pharmacy-scoped roles")
  void signIn() {
    var tokens = signInStaff(LAXMI);

    var claims = jwtClaims(tokens.get("accessToken").asText());
    assertThat(claims.get("realm").asText()).isEqualTo("workforce");
    assertThat(claims.get("roles").toString())
        .contains("pharmacy_pharmacist@f0000000-0000-4000-8000-000000000001");
    assertThat(claims.get("amr").toString()).contains("pwd").contains("mfa");
    assertThat(tokens.get("realm").asText()).isEqualTo("WORKFORCE");
    assertThat(hasSignedIn(LAXMI)).isTrue();
    assertThat(loginEvents(LAXMI, "sign_in")).isEqualTo(1);
  }

  @Test
  @DisplayName("the e-mail address is matched without regard to case")
  void emailIsCaseInsensitive() {
    var challenge = staffPasswordStep("Laxmi@JagannathMedical.IN");
    assertThat(challenge.get("step").asText()).isEqualTo("TOTP");
  }

  @Test
  @DisplayName("wrong password and unknown e-mail get the same answer")
  void genericFailure() throws Exception {
    post(LOGIN, Map.of("email", LAXMI, "password", "not the password"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH006"));
    post(LOGIN, Map.of("email", "nobody@healthram.in", "password", "not the password"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH006"));
    assertThat(loginEvents(LAXMI, "password_failed")).isEqualTo(1);
  }

  @Test
  @DisplayName("a consumer account cannot use the staff sign-in")
  void consumerCannotUseStaffLogin() throws Exception {
    signInConsumer("9437000001");
    post(LOGIN, Map.of("email", "sunita@example.com", "password", TestDatabase.STAFF_PASSWORD))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("5 wrong passwords lock the account for 15 minutes, even for the right password")
  void lockoutAfterFiveFailures() throws Exception {
    for (int i = 0; i < 5; i++) {
      post(LOGIN, Map.of("email", MEERA, "password", "wrong-" + i))
          .andExpect(status().isUnauthorized());
    }
    post(LOGIN, Map.of("email", MEERA, "password", TestDatabase.STAFF_PASSWORD))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH006"));
    assertThat(auditLines()).anyMatch(l -> l.contains("ACCOUNT_LOCKED"));

    clock.advance(Duration.ofMinutes(16));
    assertThat(staffPasswordStep(MEERA).get("step").asText()).isEqualTo("TOTP");
  }

  @Test
  @DisplayName("a completed sign-in starts the failure count again")
  void signInResetsCounter() throws Exception {
    for (int i = 0; i < 4; i++) {
      post(LOGIN, Map.of("email", MEERA, "password", "wrong-" + i));
    }
    signInStaff(MEERA);
    for (int i = 0; i < 4; i++) {
      post(LOGIN, Map.of("email", MEERA, "password", "again-" + i));
    }
    staffPasswordStep(MEERA);
  }

  @Test
  @DisplayName("a disabled account is refused after the password")
  void disabledAccount() throws Exception {
    jdbc.sql("UPDATE identity.user_account SET status = 'disabled' WHERE email = ?")
        .param(MEERA)
        .update();
    post(LOGIN, Map.of("email", MEERA, "password", TestDatabase.STAFF_PASSWORD))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH010"));
  }

  @Test
  @DisplayName("wrong authenticator codes count down; the 5th ends the sign-in attempt")
  void wrongCodes() throws Exception {
    var challengeId = staffPasswordStep(LAXMI).get("challengeId").asText();
    var right = nextTotpCode(TestDatabase.STAFF_TOTP_SECRET);
    for (int i = 0; i < 4; i++) {
      staffCodeStep(challengeId, wrongCode(right))
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.errorCode").value("HRAUTH014"));
    }
    staffCodeStep(challengeId, wrongCode(right))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH009"));
    staffCodeStep(challengeId, right)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH009"));
    assertThat(loginEvents(LAXMI, "mfa_failed")).isEqualTo(5);
  }

  @Test
  @DisplayName("a challenge can be completed only once, and a code only used once")
  void singleUse() throws Exception {
    var challengeId = staffPasswordStep(LAXMI).get("challengeId").asText();
    var code = nextTotpCode(TestDatabase.STAFF_TOTP_SECRET);
    expectOk(staffCodeStep(challengeId, code));

    staffCodeStep(challengeId, code)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH009"));

    var second = staffPasswordStep(LAXMI).get("challengeId").asText();
    staffCodeStep(second, code)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH014"));
  }

  @Test
  @DisplayName("a made-up challenge id is refused")
  void forgedChallenge() throws Exception {
    staffCodeStep("made-up-challenge-id", "123456")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH009"));
  }

  @Test
  @DisplayName("a pending owner sets up the authenticator at first sign-in and becomes active")
  void firstSignInEnrolment() throws Exception {
    var challenge = staffPasswordStep(PRADEEP);
    assertThat(challenge.get("step").asText()).isEqualTo("TOTP_ENROLMENT");
    var secret = challenge.get("enrolment").get("secret").asText();
    assertThat(challenge.get("enrolment").get("otpauthUri").asText())
        .startsWith("otpauth://totp/")
        .contains("issuer=HealthRam");
    assertThat(redisDump()).doesNotContain(secret);

    var tokens =
        body(expectOk(staffCodeStep(challenge.get("challengeId").asText(), nextTotpCode(secret))));

    assertThat(tokens.get("accessToken").asText()).isNotBlank();
    assertThat(accountStatus(PRADEEP)).isEqualTo("active");
    assertThat(
            jdbc.sql(
                    """
                    SELECT count(*) FROM identity.credential c
                      JOIN identity.user_account u ON u.id = c.user_id
                     WHERE u.email = ? AND c.kind = 'totp' AND c.revoked_at IS NULL
                    """)
                .param(PRADEEP)
                .query(Long.class)
                .single())
        .isEqualTo(1);

    // From now on he signs in like everyone else.
    var next = staffPasswordStep(PRADEEP);
    assertThat(next.get("step").asText()).isEqualTo("TOTP");
    expectOk(staffCodeStep(next.get("challengeId").asText(), nextTotpCode(secret)));
  }

  @Test
  @DisplayName("a wrong code during set-up leaves the account pending")
  void enrolmentWithWrongCode() throws Exception {
    var challenge = staffPasswordStep(PRADEEP);
    var right = nextTotpCode(challenge.get("enrolment").get("secret").asText());
    staffCodeStep(challenge.get("challengeId").asText(), wrongCode(right))
        .andExpect(status().isUnauthorized());
    assertThat(accountStatus(PRADEEP)).isEqualTo("pending");
  }

  @Test
  @DisplayName("passwords are re-hashed with Argon2id at sign-in")
  void hashUpgrade() {
    assertThat(passwordHash(LAXMI)).startsWith("{bcrypt}");
    staffPasswordStep(LAXMI);
    assertThat(passwordHash(LAXMI)).startsWith("{argon2}$argon2id$");
  }

  @Test
  @DisplayName("the sample data's placeholder hashes never match")
  void placeholderHashes() throws Exception {
    jdbc.sql(
            """
            UPDATE identity.credential SET secret_hash = '$argon2id$v=19$m=65536,t=3,p=4$DEV-ONLY$pwd-07'
             WHERE kind = 'password'
               AND user_id = (SELECT id FROM identity.user_account WHERE email = ?)
            """)
        .param(MEERA)
        .update();
    post(LOGIN, Map.of("email", MEERA, "password", "pwd-07")).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("one IP address may try 30 staff sign-ins an hour")
  void rateLimitPerIp() throws Exception {
    for (int i = 0; i < 30; i++) {
      postFrom(LOGIN, Map.of("email", "x" + i + "@healthram.in", "password", "p"), "198.51.100.9");
    }
    postFrom(LOGIN, Map.of("email", LAXMI, "password", "p"), "198.51.100.9")
        .andExpect(status().isTooManyRequests());
    postFrom(LOGIN, Map.of("email", LAXMI, "password", "p"), "198.51.100.10")
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("changing the password needs the current one and meets the policy")
  void changePasswordChecks() throws Exception {
    var access = signInStaff(LAXMI).get("accessToken").asText();

    post(
            PASSWORD,
            access,
            Map.of("currentPassword", "wrong", "newPassword", "a long new passphrase"))
        .andExpect(status().isUnauthorized());
    post(
            PASSWORD,
            access,
            Map.of("currentPassword", TestDatabase.STAFF_PASSWORD, "newPassword", "short"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH011"));
  }

  @Test
  @DisplayName("a password change signs out every other session but keeps this one")
  void changePasswordRevokesOtherSessions() throws Exception {
    var laptop = signInStaff(LAXMI);
    var tablet = signInStaff(LAXMI);

    post(
            PASSWORD,
            laptop.get("accessToken").asText(),
            Map.of(
                "currentPassword",
                TestDatabase.STAFF_PASSWORD,
                "newPassword",
                "a brand new long passphrase"))
        .andExpect(status().isNoContent());

    post("/v1/auth/token/refresh", Map.of("refreshToken", tablet.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
    expectOk(
        post(
            "/v1/auth/token/refresh", Map.of("refreshToken", laptop.get("refreshToken").asText())));
    post(LOGIN, Map.of("email", LAXMI, "password", TestDatabase.STAFF_PASSWORD))
        .andExpect(status().isUnauthorized());
    expectOk(post(LOGIN, Map.of("email", LAXMI, "password", "a brand new long passphrase")));
  }

  @Test
  @DisplayName("a consumer cannot change a staff password")
  void consumerCannotChangePassword() throws Exception {
    var access = signInConsumer("9437000001").get("accessToken").asText();
    post(PASSWORD, access, Map.of("currentPassword", "x", "newPassword", "a long new passphrase"))
        .andExpect(status().isForbidden());
  }

  private long loginEvents(String email, String event) {
    return jdbc.sql(
            """
            SELECT count(*) FROM identity.login_event e
              JOIN identity.user_account u ON u.id = e.user_id
             WHERE u.email = ? AND e.event::text = ?
            """)
        .param(email)
        .param(event)
        .query(Long.class)
        .single();
  }

  private boolean hasSignedIn(String email) {
    return jdbc.sql("SELECT last_login_at IS NOT NULL FROM identity.user_account WHERE email = ?")
        .param(email)
        .query(Boolean.class)
        .single();
  }

  private String accountStatus(String email) {
    return jdbc.sql("SELECT status::text FROM identity.user_account WHERE email = ?")
        .param(email)
        .query(String.class)
        .single();
  }

  private String passwordHash(String email) {
    return jdbc.sql(
            """
            SELECT c.secret_hash FROM identity.credential c
              JOIN identity.user_account u ON u.id = c.user_id
             WHERE u.email = ? AND c.kind = 'password' AND c.revoked_at IS NULL
            """)
        .param(email)
        .query(String.class)
        .single();
  }
}
