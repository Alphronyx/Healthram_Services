/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.security;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A role held by an account, with its pharmacy scope.
 *
 * <p>In access tokens a grant is written as {@code <role code>} or {@code <role code>@<pharmacy
 * id>}, for example {@code pharmacy_staff@f0000000-0000-4000-8000-000000000001}.
 *
 * @param role the role
 * @param pharmacyId the pharmacy, for {@linkplain Role#isScopedToPharmacy() pharmacy roles}; {@code
 *     null} otherwise
 */
public record RoleGrant(Role role, UUID pharmacyId) {

  private static final char SCOPE_SEPARATOR = '@';

  /**
   * Validates the grant.
   *
   * @throws IllegalArgumentException if a pharmacy role has no pharmacy, or another role has one
   */
  public RoleGrant {
    Objects.requireNonNull(role, "role");
    if (role.isScopedToPharmacy() != (pharmacyId != null)) {
      throw new IllegalArgumentException(
          role.isScopedToPharmacy()
              ? "Role " + role.code() + " needs a pharmacy"
              : "Role " + role.code() + " is not scoped to a pharmacy");
    }
  }

  /**
   * Creates a grant of a role that is not scoped to a pharmacy.
   *
   * @param role the role
   * @return the grant
   */
  public static RoleGrant of(Role role) {
    return new RoleGrant(role, null);
  }

  /**
   * Returns the token form of this grant.
   *
   * @return for example {@code support} or {@code pharmacy_owner@<uuid>}
   */
  public String toClaim() {
    return pharmacyId == null ? role.code() : role.code() + SCOPE_SEPARATOR + pharmacyId;
  }

  /**
   * Parses the token form of a grant.
   *
   * @param claim for example {@code pharmacy_owner@<uuid>}
   * @return the grant, or empty if the value is malformed or names an unknown role
   */
  public static Optional<RoleGrant> fromClaim(String claim) {
    if (claim == null) {
      return Optional.empty();
    }
    var at = claim.indexOf(SCOPE_SEPARATOR);
    var code = at < 0 ? claim : claim.substring(0, at);
    try {
      var pharmacy = at < 0 ? null : UUID.fromString(claim.substring(at + 1));
      return Role.fromCode(code).map(role -> new RoleGrant(role, pharmacy));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
