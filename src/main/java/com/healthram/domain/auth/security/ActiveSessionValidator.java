/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import com.healthram.common.security.TokenClaims;
import com.healthram.domain.auth.service.SessionService;

import lombok.RequiredArgsConstructor;

/**
 * Rejects access tokens whose session has ended.
 *
 * <p>A JWT stays cryptographically valid until it expires. This check makes sign-out, "sign out
 * everywhere", account disabling and refresh-token-reuse detection take effect immediately, instead
 * of after the access token expires (OWASP JWT Cheat Sheet, token revocation).
 *
 * <p>{@code JwtConfig} adds every {@link OAuth2TokenValidator} bean to the access-token decoder.
 * The check reads {@code identity.session} and the account status; if the database is unavailable
 * the request fails: the service fails closed.
 */
@Component
@RequiredArgsConstructor
public class ActiveSessionValidator implements OAuth2TokenValidator<Jwt> {

  private static final OAuth2Error SESSION_ENDED =
      new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The session has ended", null);

  private final SessionService sessionService;

  /** {@inheritDoc} */
  @Override
  public OAuth2TokenValidatorResult validate(Jwt token) {
    String sessionId = token.getClaimAsString(TokenClaims.SESSION_ID);
    if (sessionId != null && sessionService.isActive(sessionId)) {
      return OAuth2TokenValidatorResult.success();
    }
    return OAuth2TokenValidatorResult.failure(SESSION_ENDED);
  }
}
