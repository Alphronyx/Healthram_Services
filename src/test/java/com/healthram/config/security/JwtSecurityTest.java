/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import com.healthram.common.security.Role;
import com.healthram.common.security.TokenClaims;
import com.healthram.domain.auth.security.ActiveSessionValidator;
import com.healthram.domain.auth.service.SessionService;
import com.healthram.domain.auth.service.impl.JwtAccessTokenService;
import com.healthram.support.TestFixtures;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * Verifies that the access-token decoder enforces RFC 8725 / OWASP JWT controls: fixed algorithm,
 * server-side keys only, {@code typ}, issuer, audience, expiry, required claims and session
 * revocation.
 */
class JwtSecurityTest {

  private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
  private static final String SESSION_ID = "5e550000-0000-4000-8000-000000000001";

  private final JwtConfig jwtConfig = new JwtConfig();
  private final SessionService sessionService = mock(SessionService.class);

  private JwtKeys keys;
  private JwtDecoder decoder;
  private JwtAccessTokenService tokenService;

  @BeforeEach
  void setUp() {
    when(sessionService.isActive(anyString())).thenReturn(true);
    var properties = TestFixtures.jwtProperties(TestFixtures.AUDIENCE);
    keys = jwtConfig.jwtKeys(properties);
    decoder = decoderWith(keys, Clock.fixed(NOW, ZoneOffset.UTC));
    tokenService =
        new JwtAccessTokenService(
            jwtConfig.jwtEncoder(keys), keys, properties, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void acceptsValidTokenAndExposesClaims() {
    var userId = UUID.randomUUID();
    var token =
        tokenService.issue(
            TestFixtures.subject(userId, Role.PHARMACIST, SESSION_ID), Duration.ofMinutes(10));

    var jwt = decoder.decode(token.value());

    assertThat(jwt.getSubject()).isEqualTo(userId.toString());
    assertThat(jwt.getClaimAsStringList(TokenClaims.ROLES)).containsExactly("pharmacist");
    assertThat(jwt.getClaimAsString(TokenClaims.SESSION_ID)).isEqualTo(SESSION_ID);
    assertThat(jwt.getId()).isEqualTo(token.tokenId());
    assertThat(jwt.getHeaders()).containsEntry("alg", "ES384").containsEntry("typ", "at+jwt");
    assertThat(jwt.getHeaders()).containsEntry("kid", keys.signingKeyId());
  }

  @Test
  void tokenContainsNoPersonalData() {
    var token =
        tokenService.issue(
            TestFixtures.subject(UUID.randomUUID(), Role.PATIENT, SESSION_ID),
            Duration.ofMinutes(5));
    var payload =
        new String(
            Base64.getUrlDecoder().decode(token.value().split("\\.")[1]), StandardCharsets.UTF_8);
    assertThat(payload).doesNotContain("+91").doesNotContain("@");
  }

  @Test
  void rejectsTamperedSignature() {
    var token =
        tokenService.issue(
            TestFixtures.subject(UUID.randomUUID(), Role.ADMIN, SESSION_ID), Duration.ofMinutes(5));
    var parts = token.value().split("\\.");
    var forgedPayload =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                    .replace("\"admin\"", "\"patient\"")
                    .getBytes(StandardCharsets.UTF_8));
    var forged = parts[0] + "." + forgedPayload + "." + parts[2];

    assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsUnsignedAlgNoneToken() {
    var header =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                "{\"alg\":\"none\",\"typ\":\"at+jwt\"}".getBytes(StandardCharsets.UTF_8));
    var valid =
        tokenService.issue(
            TestFixtures.subject(UUID.randomUUID(), Role.ADMIN, SESSION_ID), Duration.ofMinutes(5));
    var unsigned = header + "." + valid.value().split("\\.")[1] + ".";

    assertThatThrownBy(() -> decoder.decode(unsigned)).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsHmacTokenSignedWithPublicKeyMaterial() throws Exception {
    // Algorithm-confusion attack: sign HS256 using the public key as the HMAC secret.
    var secret = keys.signingKey().toPublicJWK().toJSONString().getBytes(StandardCharsets.UTF_8);
    var jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS256)
                .type(new JOSEObjectType("at+jwt"))
                .keyID(keys.signingKeyId())
                .build(),
            validClaims().build());
    jwt.sign(new MACSigner(secret));

    assertThatThrownBy(() -> decoder.decode(jwt.serialize())).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsTokenSignedByAnotherKey() {
    var otherKeys = new JwtConfig().jwtKeys(TestFixtures.jwtProperties(TestFixtures.AUDIENCE));
    var foreign =
        new JwtAccessTokenService(
            jwtConfig.jwtEncoder(otherKeys),
            otherKeys,
            TestFixtures.jwtProperties(TestFixtures.AUDIENCE),
            Clock.fixed(NOW, ZoneOffset.UTC));
    var token =
        foreign.issue(
            TestFixtures.subject(UUID.randomUUID(), Role.ADMIN, SESSION_ID), Duration.ofMinutes(5));

    assertThatThrownBy(() -> decoder.decode(token.value())).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsWrongAudience() {
    var otherAudience =
        new JwtAccessTokenService(
            jwtConfig.jwtEncoder(keys),
            keys,
            TestFixtures.jwtProperties("some-other-api"),
            Clock.fixed(NOW, ZoneOffset.UTC));
    var token =
        otherAudience.issue(
            TestFixtures.subject(UUID.randomUUID(), Role.ADMIN, SESSION_ID), Duration.ofMinutes(5));

    assertThatThrownBy(() -> decoder.decode(token.value())).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsExpiredToken() {
    var token =
        tokenService.issue(
            TestFixtures.subject(UUID.randomUUID(), Role.ADMIN, SESSION_ID), Duration.ofMinutes(5));
    var later = decoderWith(keys, Clock.fixed(NOW.plus(Duration.ofMinutes(6)), ZoneOffset.UTC));

    assertThatThrownBy(() -> later.decode(token.value())).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsTokenWithoutAccessTokenType() throws Exception {
    var jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.ES384).keyID(keys.signingKeyId()).build(),
            validClaims().build());
    jwt.sign(new com.nimbusds.jose.crypto.ECDSASigner(keys.signingKey()));

    assertThatThrownBy(() -> decoder.decode(jwt.serialize())).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsTokenOfRevokedSession() {
    var token =
        tokenService.issue(
            TestFixtures.subject(UUID.randomUUID(), Role.PATIENT, SESSION_ID),
            Duration.ofMinutes(5));
    when(sessionService.isActive(SESSION_ID)).thenReturn(false);

    assertThatThrownBy(() -> decoder.decode(token.value())).isInstanceOf(JwtException.class);
  }

  private JwtDecoder decoderWith(JwtKeys jwtKeys, Clock clock) {
    @SuppressWarnings("unchecked")
    ObjectProvider<OAuth2TokenValidator<Jwt>> validators = mock(ObjectProvider.class);
    when(validators.orderedStream())
        .thenAnswer(invocation -> Stream.of(new ActiveSessionValidator(sessionService)));
    return jwtConfig.jwtDecoder(
        jwtKeys, TestFixtures.jwtProperties(TestFixtures.AUDIENCE), validators, clock);
  }

  private static JWTClaimsSet.Builder validClaims() {
    return new JWTClaimsSet.Builder()
        .issuer(TestFixtures.ISSUER)
        .audience(List.of(TestFixtures.AUDIENCE))
        .subject(UUID.randomUUID().toString())
        .issueTime(java.util.Date.from(NOW))
        .notBeforeTime(java.util.Date.from(NOW))
        .expirationTime(java.util.Date.from(NOW.plusSeconds(300)))
        .jwtID(UUID.randomUUID().toString())
        .claim(TokenClaims.SESSION_ID, SESSION_ID)
        .claim(TokenClaims.REALM, "workforce")
        .claim(TokenClaims.ROLES, List.of("admin"));
  }
}
