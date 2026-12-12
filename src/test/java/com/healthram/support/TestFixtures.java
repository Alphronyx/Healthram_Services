/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.healthram.common.security.Role;
import com.healthram.common.security.RoleGrant;
import com.healthram.config.security.JwtProperties;
import com.healthram.domain.auth.enums.AuthMethod;
import com.healthram.domain.auth.model.TokenSubject;

/** Shared values for unit tests that build security objects by hand. */
public final class TestFixtures {

  /** Token issuer used in unit tests. */
  public static final String ISSUER = "https://test.healthram.local";

  /** Token audience used in unit tests. */
  public static final String AUDIENCE = "healthram-api";

  /** A pharmacy id for pharmacy-scoped roles. */
  public static final UUID PHARMACY_ID = UUID.fromString("f0000000-0000-4000-8000-000000000001");

  private TestFixtures() {}

  /**
   * Returns JWT settings with a temporary signing key.
   *
   * @param audience the audience
   * @return the settings
   */
  public static JwtProperties jwtProperties(String audience) {
    return new JwtProperties(ISSUER, audience, null, null, List.of(), true, Duration.ofSeconds(30));
  }

  /**
   * Returns a token subject holding one role.
   *
   * @param userId the account
   * @param role the role; pharmacy roles get {@link #PHARMACY_ID}
   * @param sessionId the session id, a UUID
   * @return the subject
   */
  public static TokenSubject subject(UUID userId, Role role, String sessionId) {
    var grant = new RoleGrant(role, role.isScopedToPharmacy() ? PHARMACY_ID : null);
    return new TokenSubject(
        userId,
        role.realm(),
        Set.of(grant),
        UUID.fromString(sessionId),
        Instant.parse("2026-12-09T09:59:00Z"),
        role.realm() == com.healthram.common.security.Realm.CONSUMER
            ? AuthMethod.OTP
            : AuthMethod.PASSWORD_TOTP);
  }
}
