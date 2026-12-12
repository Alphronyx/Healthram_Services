/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.healthram.common.security.Realm;
import com.healthram.common.security.RoleGrant;
import com.healthram.domain.auth.model.IssuedTokens;

/**
 * Tokens returned after sign-in or refresh, shaped like an OAuth 2.0 token response (RFC 6749
 * §5.1).
 *
 * <p>Clients send {@code accessToken} as {@code Authorization: Bearer <token>}. Mobile apps must
 * keep {@code refreshToken} in the platform keystore (Android Keystore / iOS Keychain), never in
 * plain storage. Each refresh returns a new refresh token and invalidates the old one.
 *
 * @param accessToken the JWT access token
 * @param tokenType always {@code Bearer}
 * @param expiresIn access-token lifetime in seconds
 * @param refreshToken the single-use refresh token
 * @param refreshExpiresIn seconds until the refresh token expires if unused
 * @param userId the account id
 * @param realm {@code CONSUMER} or {@code WORKFORCE}
 * @param roles the roles, as in the token: {@code patient}, {@code pharmacy_owner@<pharmacyId>}, …
 * @param newAccount consumer sign-in only: {@code true} if this sign-in created the account
 * @param nextStep consumer sign-in only: where the app goes next
 */
public record TokenResponse(
    String accessToken,
    String tokenType,
    long expiresIn,
    String refreshToken,
    long refreshExpiresIn,
    String userId,
    Realm realm,
    List<String> roles,
    Boolean newAccount,
    NextStep nextStep) {

  /**
   * Creates a response for a refresh or a staff sign-in.
   *
   * @param tokens the issued tokens
   * @param now the current time
   * @return the response
   */
  public static TokenResponse from(IssuedTokens tokens, Instant now) {
    return from(tokens, now, null, null);
  }

  /**
   * Creates a response for a consumer sign-in.
   *
   * @param tokens the issued tokens
   * @param now the current time
   * @param newAccount whether the account was just created
   * @param nextStep where the app goes next
   * @return the response
   */
  public static TokenResponse from(
      IssuedTokens tokens, Instant now, Boolean newAccount, NextStep nextStep) {
    var subject = tokens.subject();
    return new TokenResponse(
        tokens.accessToken().value(),
        "Bearer",
        secondsUntil(now, tokens.accessToken().expiresAt()),
        tokens.refreshToken(),
        secondsUntil(now, tokens.refreshTokenExpiresAt()),
        subject.userId().toString(),
        subject.realm(),
        subject.roles().stream().map(RoleGrant::toClaim).sorted().toList(),
        newAccount,
        nextStep);
  }

  private static long secondsUntil(Instant now, Instant then) {
    return Math.max(0, Duration.between(now, then).toSeconds());
  }

  /** Returns a description without the tokens, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "TokenResponse[userId=" + userId + ", realm=" + realm + ", expiresIn=" + expiresIn + "]";
  }
}
