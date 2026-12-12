/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.security;

import java.io.Serial;
import java.util.Collection;
import java.util.Map;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

/**
 * Spring Security {@code Authentication} for a request carrying a verified access token.
 *
 * <p>The principal is an {@link AuthenticatedUser}; the verified {@link Jwt} stays available as the
 * {@linkplain #getToken() token}.
 */
public class AuthenticatedUserToken extends AbstractOAuth2TokenAuthenticationToken<Jwt> {

  @Serial private static final long serialVersionUID = 1L;

  private final AuthenticatedUser user;

  /**
   * Creates an authenticated token.
   *
   * @param jwt the verified access token
   * @param user the user resolved from the token
   * @param authorities the granted authorities
   */
  public AuthenticatedUserToken(
      Jwt jwt, AuthenticatedUser user, Collection<? extends GrantedAuthority> authorities) {
    super(jwt, user, jwt, authorities);
    this.user = user;
    setAuthenticated(true);
  }

  /** {@inheritDoc} */
  @Override
  public Map<String, Object> getTokenAttributes() {
    return getToken().getClaims();
  }

  /**
   * Returns the user id, so that {@code Authentication#getName()} is the account id.
   *
   * @return the user id as a string
   */
  @Override
  public String getName() {
    return user.userId().toString();
  }

  /**
   * Returns the authenticated user.
   *
   * @return the user
   */
  public AuthenticatedUser getUser() {
    return user;
  }
}
