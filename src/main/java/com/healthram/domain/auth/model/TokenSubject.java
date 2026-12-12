/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.healthram.common.security.Realm;
import com.healthram.common.security.RoleGrant;
import com.healthram.domain.auth.enums.AuthMethod;

/**
 * Everything an access token says about its holder.
 *
 * @param userId the account id ({@code sub})
 * @param realm the realm ({@code realm})
 * @param roles the live role grants ({@code roles})
 * @param sessionId the session ({@code sid})
 * @param authenticatedAt when the user signed in ({@code auth_time})
 * @param method how they signed in ({@code amr})
 */
public record TokenSubject(
    UUID userId,
    Realm realm,
    Set<RoleGrant> roles,
    UUID sessionId,
    Instant authenticatedAt,
    AuthMethod method) {

  /** Makes the role set immutable. */
  public TokenSubject {
    roles = Set.copyOf(roles);
  }
}
