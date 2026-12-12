/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.security;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The caller of the current request, taken from a verified access token.
 *
 * <p>Controllers receive it with {@code @AuthenticationPrincipal AuthenticatedUser user}.
 *
 * @param userId the account id (token {@code sub})
 * @param realm consumer or workforce (token {@code realm})
 * @param roles the roles held when the token was issued (token {@code roles})
 * @param sessionId the server-side session the token belongs to (token {@code sid})
 * @param tokenId the unique token id (token {@code jti})
 * @param expiresAt when the access token expires
 * @param authenticatedAt when the user last proved who they are (token {@code auth_time}); used to
 *     ask for a fresh sign-in before sensitive changes
 */
public record AuthenticatedUser(
    UUID userId,
    Realm realm,
    Set<RoleGrant> roles,
    String sessionId,
    String tokenId,
    Instant expiresAt,
    Instant authenticatedAt) {

  /** Makes the role set immutable. */
  public AuthenticatedUser {
    roles = Set.copyOf(roles);
  }

  /**
   * Reports whether the user holds a role, at any pharmacy.
   *
   * @param role the role to check
   * @return {@code true} if held
   */
  public boolean hasRole(Role role) {
    return roles.stream().anyMatch(grant -> grant.role() == role);
  }

  /**
   * Returns the pharmacies where the user holds a pharmacy role.
   *
   * @return the pharmacy ids; empty for users without pharmacy roles
   */
  public Set<UUID> pharmacyIds() {
    return roles.stream()
        .map(RoleGrant::pharmacyId)
        .filter(Objects::nonNull)
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * Reports whether the user signed in as a consumer (patient or caregiver).
   *
   * @return {@code true} for the consumer realm
   */
  public boolean isConsumer() {
    return realm == Realm.CONSUMER;
  }
}
