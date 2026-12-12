/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.healthram.common.security.RoleGrant;
import com.healthram.common.security.TokenClaims;
import com.healthram.config.security.JwtKeys;
import com.healthram.config.security.JwtProperties;
import com.healthram.domain.auth.model.AccessToken;
import com.healthram.domain.auth.model.TokenSubject;
import com.healthram.domain.auth.service.AccessTokenService;

import lombok.RequiredArgsConstructor;

/**
 * {@link AccessTokenService} that signs JWTs with ES384.
 *
 * <p>Header: {@code alg=ES384}, {@code typ=at+jwt}, {@code kid}. Claims: {@code iss}, {@code aud},
 * {@code sub} (account id), {@code iat}, {@code nbf}, {@code exp}, {@code jti}, {@code sid}, {@code
 * realm}, {@code roles}, {@code auth_time} and {@code amr}. No personal data is included.
 */
@Service
@RequiredArgsConstructor
public class JwtAccessTokenService implements AccessTokenService {

  private final JwtEncoder jwtEncoder;
  private final JwtKeys jwtKeys;
  private final JwtProperties jwtProperties;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public AccessToken issue(TokenSubject subject, Duration ttl) {
    var now = clock.instant();
    var expiresAt = now.plus(ttl);
    var tokenId = UUID.randomUUID().toString();

    var header =
        JwsHeader.with(SignatureAlgorithm.ES384)
            .type(TokenClaims.ACCESS_TOKEN_TYPE)
            .keyId(jwtKeys.signingKeyId())
            .build();
    List<String> roles = subject.roles().stream().map(RoleGrant::toClaim).sorted().toList();
    var claims =
        JwtClaimsSet.builder()
            .issuer(jwtProperties.issuer())
            .audience(List.of(jwtProperties.audience()))
            .subject(subject.userId().toString())
            .issuedAt(now)
            .notBefore(now)
            .expiresAt(expiresAt)
            .id(tokenId)
            .claim(TokenClaims.SESSION_ID, subject.sessionId().toString())
            .claim(TokenClaims.REALM, subject.realm().dbValue())
            .claim(TokenClaims.ROLES, roles)
            .claim(TokenClaims.AUTH_TIME, subject.authenticatedAt().getEpochSecond())
            .claim(TokenClaims.AMR, subject.method().amr())
            .build();

    var jwt = jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
    return new AccessToken(jwt.getTokenValue(), tokenId, expiresAt);
  }
}
