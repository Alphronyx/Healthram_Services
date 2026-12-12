/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.healthram.common.security.Role;
import com.healthram.support.SecurityIntegrationTest;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;

/** Every protected request needs a genuine, unexpired access token of a live session. */
class AccessTokenProtectionTest extends SecurityIntegrationTest {

  /** Sunita Mohanty, sample patient. */
  private static final String MOBILE = "9437000001";

  private static final String LOGOUT = "/v1/auth/logout";
  private static final String ME = "/v1/auth/logout-all";
  private static final String STAFF_ONLY = "/v1/auth/staff/password";

  private String accessToken;
  private String userId;

  @BeforeEach
  void signIn() {
    var tokens = signInConsumer(MOBILE);
    accessToken = tokens.get("accessToken").asText();
    userId = tokens.get("userId").asText();
  }

  @Test
  @DisplayName("no token: 401 with a Bearer challenge and a problem+json body")
  void noToken() throws Exception {
    post(LOGOUT, Map.of())
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.errorCode").value("HRAUTH003"));
  }

  @Test
  @DisplayName("a garbage token: 401 invalid_token")
  void garbageToken() throws Exception {
    post(LOGOUT, "not-a-jwt", null)
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")))
        .andExpect(jsonPath("$.errorCode").value("HRAUTH003"));
  }

  @Test
  @DisplayName("HTTP Basic is not an accepted scheme")
  void basicAuthIsIgnored() throws Exception {
    perform(
            MockMvcRequestBuilders.post(LOGOUT)
                .header(HttpHeaders.AUTHORIZATION, "Basic YWRtaW46YWRtaW4="))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("a genuine token is accepted")
  void validToken() throws Exception {
    post(LOGOUT, accessToken, null).andExpect(status().isNoContent());
  }

  @Test
  @DisplayName("an unsigned token (alg none) is rejected")
  void algNone() throws Exception {
    var parts = accessToken.split("\\.");
    var header = b64("{\"alg\":\"none\",\"typ\":\"at+jwt\"}");
    post(LOGOUT, header + "." + parts[1] + ".", null).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("changing the role in the payload breaks the signature")
  void tamperedRole() throws Exception {
    var parts = accessToken.split("\\.");
    var claims = (ObjectNode) jwtClaims(accessToken);
    claims.putArray("roles").add("admin");
    var forged = parts[0] + "." + b64(claims.toString()) + "." + parts[2];

    post(ME, forged, Map.of()).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("a token signed by another key that claims the server's kid is rejected")
  void foreignKeyWithServerKid() throws Exception {
    var kid = jwtHeader(accessToken).get("kid").asText();
    var attackerKey = new ECKeyGenerator(Curve.P_384).keyID(kid).generate();
    var claims = (ObjectNode) jwtClaims(accessToken);
    claims.putArray("roles").add("admin");
    var jws =
        new JWSObject(
            new JWSHeader.Builder(JWSAlgorithm.ES384)
                .keyID(kid)
                .type(new JOSEObjectType("at+jwt"))
                .build(),
            new Payload(claims.toString()));
    jws.sign(new ECDSASigner(attackerKey));

    post(ME, jws.serialize(), Map.of()).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("an HS256 token keyed with the public JWKS (algorithm confusion) is rejected")
  void algorithmConfusion() throws Exception {
    var jwks =
        perform(get("/.well-known/jwks.json")).andReturn().getResponse().getContentAsString();
    var claims = (ObjectNode) jwtClaims(accessToken);
    claims.putArray("roles").add("admin");
    var jws =
        new JWSObject(
            new JWSHeader.Builder(JWSAlgorithm.HS256)
                .keyID(jwtHeader(accessToken).get("kid").asText())
                .type(new JOSEObjectType("at+jwt"))
                .build(),
            new Payload(claims.toString()));
    jws.sign(new MACSigner(jwks.getBytes(StandardCharsets.UTF_8)));

    post(ME, jws.serialize(), Map.of()).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("a token is refused once it has expired (15 minutes for patients)")
  void expiredToken() throws Exception {
    var changePassword = Map.of("currentPassword", "x", "newPassword", "another-long-password");
    clock.advance(Duration.ofMinutes(14));
    // Still valid: authenticated, then forbidden because a patient is not staff.
    post(STAFF_ONLY, accessToken, changePassword).andExpect(status().isForbidden());

    clock.advance(Duration.ofMinutes(2));
    post(LOGOUT, accessToken, null)
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")));
  }

  @Test
  @DisplayName("a consumer token cannot reach staff endpoints")
  void patientIsForbiddenFromStaffEndpoints() throws Exception {
    post(
            STAFF_ONLY,
            accessToken,
            Map.of("currentPassword", "x", "newPassword", "another-long-password"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH004"));
  }

  @Test
  @DisplayName("the token header is ES384 / at+jwt with a kid that JWKS publishes")
  void tokenHeaderMatchesJwks() throws Exception {
    var header = jwtHeader(accessToken);
    assertThat(header.get("alg").asText()).isEqualTo("ES384");
    assertThat(header.get("typ").asText()).isEqualTo("at+jwt");

    var jwks = body(perform(get("/.well-known/jwks.json")).andExpect(status().isOk()));
    var key = jwks.get("keys").get(0);
    assertThat(key.get("kid").asText()).isEqualTo(header.get("kid").asText());
    assertThat(key.get("kty").asText()).isEqualTo("EC");
    assertThat(key.get("crv").asText()).isEqualTo("P-384");
    assertThat(key.has("d")).as("private key part must never be published").isFalse();
  }

  @Test
  @DisplayName("claims identify user, session and role, and carry no personal data")
  void claimsHaveNoPersonalData() throws Exception {
    var claims = jwtClaims(accessToken);
    assertThat(claims.get("sub").asText()).isEqualTo(userId);
    assertThat(claims.get("iss").asText()).isEqualTo("https://test.healthram.local");
    assertThat(claims.has("sid")).isTrue();
    assertThat(claims.has("jti")).isTrue();
    assertThat(claims.get("roles").toString()).contains(Role.PATIENT.code());
    assertThat(claims.toString()).doesNotContain(MOBILE).doesNotContain("Sunita");
  }

  private static String b64(String json) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(json.getBytes(StandardCharsets.UTF_8));
  }
}
