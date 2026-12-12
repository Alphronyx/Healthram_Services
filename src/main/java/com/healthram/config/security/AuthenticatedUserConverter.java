/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.lang.NonNull;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.AuthenticatedUserToken;
import com.healthram.common.security.Realm;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.security.TokenClaims;

/**
 * Turns a verified access token into an {@link AuthenticatedUserToken} whose principal is an {@link
 * AuthenticatedUser} and whose authorities are {@code ROLE_<role>} for every role held.
 *
 * <p>A token with a malformed subject, an unknown realm, a malformed or unknown role, or a role
 * from the other realm is rejected with 401: it cannot have been issued by this service.
 */
@Component
public class AuthenticatedUserConverter implements Converter<Jwt, AuthenticatedUserToken> {

  /** {@inheritDoc} */
  @Override
  public AuthenticatedUserToken convert(@NonNull Jwt jwt) {
    var realm = parseRealm(jwt.getClaimAsString(TokenClaims.REALM));
    var grants = parseGrants(jwt.getClaimAsStringList(TokenClaims.ROLES), realm);
    var user =
        new AuthenticatedUser(
            parseUserId(jwt.getSubject()),
            realm,
            grants,
            jwt.getClaimAsString(TokenClaims.SESSION_ID),
            jwt.getId(),
            jwt.getExpiresAt(),
            parseAuthTime(jwt.getClaim(TokenClaims.AUTH_TIME)));
    var authorities =
        grants.stream()
            .map(grant -> grant.role().authority())
            .distinct()
            .map(SimpleGrantedAuthority::new)
            .toList();
    return new AuthenticatedUserToken(jwt, user, authorities);
  }

  private static Realm parseRealm(String value) {
    try {
      return Realm.fromDb(value);
    } catch (IllegalArgumentException | NullPointerException e) {
      throw new InvalidBearerTokenException("Access token has no valid realm");
    }
  }

  private static Set<RoleGrant> parseGrants(List<String> claims, Realm realm) {
    Set<RoleGrant> grants = new LinkedHashSet<>();
    for (var claim : claims == null ? List.<String>of() : claims) {
      var grant =
          RoleGrant.fromClaim(claim)
              .orElseThrow(() -> new InvalidBearerTokenException("Access token has a bad role"));
      if (grant.role().realm() != realm) {
        throw new InvalidBearerTokenException("Access token role does not match its realm");
      }
      grants.add(grant);
    }
    return grants;
  }

  private static Instant parseAuthTime(Object value) {
    return switch (value) {
      case Instant instant -> instant;
      case Number seconds -> Instant.ofEpochSecond(seconds.longValue());
      case null, default ->
          throw new InvalidBearerTokenException("Access token has no valid auth_time");
    };
  }

  private static UUID parseUserId(String subject) {
    try {
      return UUID.fromString(subject);
    } catch (IllegalArgumentException | NullPointerException e) {
      throw new InvalidBearerTokenException("Access token subject is not an account id");
    }
  }
}
