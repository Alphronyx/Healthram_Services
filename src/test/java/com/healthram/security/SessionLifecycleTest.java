/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Sessions in {@code identity.session}: refresh-token rotation, reuse detection, sign-out, the
 * signed-in devices list and the time-outs of each realm.
 */
class SessionLifecycleTest extends SecurityIntegrationTest {

  /** Sunita Mohanty, sample patient. */
  private static final String SUNITA = "9437000001";

  private static final String REFRESH = "/v1/auth/token/refresh";
  private static final String LOGOUT = "/v1/auth/logout";
  private static final String LOGOUT_ALL = "/v1/auth/logout-all";
  private static final String SESSIONS = "/v1/me/sessions";

  @Test
  @DisplayName("a refresh returns new tokens for the same session; the old refresh token stops")
  void rotation() throws Exception {
    var first = signInConsumer(SUNITA);
    var second = refresh(first);

    assertThat(second.get("refreshToken").asText())
        .isNotEqualTo(first.get("refreshToken").asText());
    assertThat(sid(second)).isEqualTo(sid(first));
    assertThat(storedHash(sid(second))).doesNotContain(second.get("refreshToken").asText());

    var third = refresh(second);
    assertThat(third.get("refreshToken").asText()).isNotBlank();
  }

  @Test
  @DisplayName("replaying a used refresh token revokes the whole session (theft detection)")
  void reuseRevokesSession() throws Exception {
    var first = signInConsumer(SUNITA);
    var second = refresh(first);

    post(REFRESH, Map.of("refreshToken", first.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH005"));

    post(REFRESH, Map.of("refreshToken", second.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
    post(LOGOUT, second.get("accessToken").asText(), null).andExpect(status().isUnauthorized());
    assertThat(revokedReason(sid(second))).isEqualTo("refresh_token_reused");
    assertThat(auditLines()).anyMatch(l -> l.contains("REFRESH_TOKEN_REUSED"));
  }

  @Test
  @DisplayName("unknown, empty and oversized refresh tokens are refused")
  void badRefreshTokens() throws Exception {
    post(REFRESH, Map.of("refreshToken", "rt-dev-hash-01"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH005"));
    post(REFRESH, Map.of("refreshToken", ""))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
    post(REFRESH, Map.of("refreshToken", "x".repeat(300))).andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("logout ends the access token and the refresh token at once")
  void logout() throws Exception {
    var tokens = signInConsumer(SUNITA);
    var access = tokens.get("accessToken").asText();

    post(LOGOUT, access, null).andExpect(status().isNoContent());

    post(LOGOUT, access, null).andExpect(status().isUnauthorized());
    post(REFRESH, Map.of("refreshToken", tokens.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
    assertThat(revokedReason(sid(tokens))).isNotNull();
  }

  @Test
  @DisplayName("logout-all ends every session of the account, including the sample one")
  void logoutAll() throws Exception {
    var phone = signInConsumer(SUNITA);
    clearOtpCooldowns();
    var tablet = signInConsumer(SUNITA);
    assertThat(liveSessions()).isEqualTo(3); // two new ones and the one from the sample data

    post(LOGOUT_ALL, phone.get("accessToken").asText(), null).andExpect(status().isNoContent());

    post(LOGOUT, tablet.get("accessToken").asText(), null).andExpect(status().isUnauthorized());
    post(REFRESH, Map.of("refreshToken", tablet.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
    assertThat(liveSessions()).isZero();
  }

  @Test
  @DisplayName("logout of one session leaves the account's other sessions alone")
  void logoutIsPerSession() throws Exception {
    var phone = signInConsumer(SUNITA);
    clearOtpCooldowns();
    var tablet = signInConsumer(SUNITA);

    post(LOGOUT, phone.get("accessToken").asText(), null).andExpect(status().isNoContent());

    refresh(tablet);
  }

  @Test
  @DisplayName("signed-in devices: listed with the current one marked, and one can be signed out")
  void signedInDevices() throws Exception {
    var phone = signInConsumer(SUNITA);
    clearOtpCooldowns();
    var tablet = signInConsumer(SUNITA);
    var access = phone.get("accessToken").asText();

    var list = body(getWith(SESSIONS, access).andExpect(status().isOk()));
    assertThat(list).hasSize(3);
    assertThat(list.findValuesAsText("deviceLabel")).contains("Redmi Note 13", "Test phone");
    var current = list.findParents("current").stream().filter(n -> n.get("current").asBoolean());
    assertThat(current.map(n -> n.get("sessionId").asText())).containsExactly(sid(phone));

    perform(delete(SESSIONS + "/" + sid(tablet)).header(HttpHeaders.AUTHORIZATION, bearer(access)))
        .andExpect(status().isNoContent());
    post(REFRESH, Map.of("refreshToken", tablet.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
    assertThat(body(getWith(SESSIONS, access))).hasSize(2);
  }

  @Test
  @DisplayName("a session of another account cannot be signed out")
  void cannotRevokeOthersSession() throws Exception {
    var sunita = signInConsumer(SUNITA);
    var rajesh = signInConsumer("9437000002");

    perform(
            delete(SESSIONS + "/" + sid(rajesh))
                .header(HttpHeaders.AUTHORIZATION, bearer(sunita.get("accessToken").asText())))
        .andExpect(status().isNotFound());
    perform(
            delete(SESSIONS + "/" + UUID.randomUUID())
                .header(HttpHeaders.AUTHORIZATION, bearer(sunita.get("accessToken").asText())))
        .andExpect(status().isNotFound());
    refresh(rajesh);
  }

  @Test
  @DisplayName("a consumer session idles out after 30 days without a refresh")
  void consumerIdleTimeout() throws Exception {
    var tokens = signInConsumer(SUNITA);
    assertThat(tokens.get("refreshExpiresIn").asLong()).isEqualTo(Duration.ofDays(30).toSeconds());

    clock.advance(Duration.ofDays(30).plusMinutes(1));

    post(REFRESH, Map.of("refreshToken", tokens.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH005"));
  }

  @Test
  @DisplayName("a consumer session ends 90 days after sign-in, however active")
  void consumerAbsoluteTimeout() throws Exception {
    var tokens = signInConsumer(SUNITA);
    for (int i = 0; i < 3; i++) {
      clock.advance(Duration.ofDays(29));
      tokens = refresh(tokens);
    }
    assertThat(tokens.get("refreshExpiresIn").asLong())
        .as("the refresh lifetime is cut to what is left of the 90 days")
        .isLessThanOrEqualTo(Duration.ofDays(3).toSeconds());

    clock.advance(Duration.ofDays(3).plusMinutes(1));
    post(REFRESH, Map.of("refreshToken", tokens.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("a staff session: 10-minute access token, 30-minute idle time-out")
  void staffSessionPolicy() throws Exception {
    var tokens = signInStaff("laxmi@jagannathmedical.in");

    assertThat(tokens.get("expiresIn").asLong()).isEqualTo(600);
    assertThat(tokens.get("refreshExpiresIn").asLong()).isEqualTo(1800);
    assertThat(
            jdbc.sql("SELECT idle_timeout_minutes FROM identity.session WHERE id = ?::uuid")
                .param(sid(tokens))
                .query(Integer.class)
                .single())
        .isEqualTo(30);

    clock.advance(Duration.ofMinutes(31));
    post(REFRESH, Map.of("refreshToken", tokens.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("disabling an account ends its sessions at once, access tokens included")
  void disabledAccount() throws Exception {
    var tokens = signInConsumer(SUNITA);
    jdbc.sql("UPDATE identity.user_account SET status = 'disabled' WHERE mobile_e164 = ?")
        .param("+91" + SUNITA)
        .update();

    getWith("/v1/me", tokens.get("accessToken").asText()).andExpect(status().isUnauthorized());
    post(REFRESH, Map.of("refreshToken", tokens.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
    assertThat(revokedReason(sid(tokens))).isEqualTo("account_inactive");
  }

  @Test
  @DisplayName("only a hash of the refresh token is stored, in the database and in Redis")
  void refreshTokenIsHashed() throws Exception {
    var first = signInConsumer(SUNITA);
    refresh(first);
    var token = first.get("refreshToken").asText();

    assertThat(
            jdbc.sql("SELECT count(*) FROM identity.session WHERE refresh_token_hash = ?")
                .param(token)
                .query(Long.class)
                .single())
        .isZero();
    assertThat(redisDump()).doesNotContain(token);
  }

  @Test
  @DisplayName("the API is stateless: no cookie or HTTP session is ever created")
  void noCookies() throws Exception {
    var otp = requestOtp(SUNITA);
    var request = new HashMap<String, Object>(Map.of("mobileNumber", SUNITA, "otp", otp));
    var result =
        post("/v1/auth/otp/verify", request)
            .andExpect(status().isOk())
            .andExpect(header().doesNotExist("Set-Cookie"))
            .andReturn();
    assertThat(result.getRequest().getSession(false)).isNull();
  }

  private JsonNode refresh(JsonNode tokens) {
    return body(
        expectOk(post(REFRESH, Map.of("refreshToken", tokens.get("refreshToken").asText()))));
  }

  private String sid(JsonNode tokens) {
    return jwtClaims(tokens.get("accessToken").asText()).get("sid").asText();
  }

  private org.springframework.test.web.servlet.ResultActions getWith(String path, String access) {
    return perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(access)));
  }

  private static String bearer(String access) {
    return "Bearer " + access;
  }

  private String storedHash(String sessionId) {
    return jdbc.sql("SELECT refresh_token_hash FROM identity.session WHERE id = ?::uuid")
        .param(sessionId)
        .query(String.class)
        .single();
  }

  private String revokedReason(String sessionId) {
    return jdbc.sql("SELECT revoked_reason FROM identity.session WHERE id = ?::uuid")
        .param(sessionId)
        .query(String.class)
        .optional()
        .orElse(null);
  }

  private long liveSessions() {
    return jdbc.sql(
            """
            SELECT count(*) FROM identity.session s
              JOIN identity.user_account u ON u.id = s.user_id
             WHERE u.mobile_e164 = ? AND u.realm = 'consumer' AND s.revoked_at IS NULL
            """)
        .param("+91" + SUNITA)
        .query(Long.class)
        .single();
  }
}
