/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.security;

/**
 * Names of the HealthRam-specific parts of an access token, shared by the code that issues tokens
 * and the code that verifies them.
 *
 * <p>Registered claims ({@code iss}, {@code sub}, {@code aud}, {@code exp}, {@code nbf}, {@code
 * iat}, {@code jti}) use Spring's {@link org.springframework.security.oauth2.jwt.JwtClaimNames}.
 * Tokens never contain personal data such as the mobile number or e-mail address: a signed JWT can
 * be read by anyone who holds it. Linked patients are not in the token either: they change (a
 * consent is withdrawn, a minor turns 18) and are checked on every request instead.
 */
public final class TokenClaims {

  /** Session id: links the access token to its server-side session so it can be revoked. */
  public static final String SESSION_ID = "sid";

  /** Realm: {@code consumer} or {@code workforce}. */
  public static final String REALM = "realm";

  /**
   * Role grants, for example {@code ["patient", "caregiver"]} or {@code ["pharmacy_staff@<id>"]}.
   */
  public static final String ROLES = "roles";

  /**
   * When the user last proved who they are, in epoch seconds (OpenID Connect {@code auth_time}).
   */
  public static final String AUTH_TIME = "auth_time";

  /** Authentication methods used, for example {@code ["pwd", "otp"]} (RFC 8176). */
  public static final String AMR = "amr";

  /** JOSE {@code typ} header value for access tokens (RFC 9068). */
  public static final String ACCESS_TOKEN_TYPE = "at+jwt";

  private TokenClaims() {}
}
