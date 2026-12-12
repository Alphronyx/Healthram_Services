/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;

/**
 * Permission checks, following {@code identity.has_permission}: a user has a permission if one of
 * their live roles carries it ({@code identity.role_permission}).
 *
 * <p>Checks read the user's roles from the database, not from the access token, so a revoked role
 * stops working at once. Use it in {@code @PreAuthorize} through the bean name {@code access}:
 *
 * <pre>{@code
 * @PreAuthorize("@access.can(principal, 'admin.users.manage')")
 * @PreAuthorize("@access.canAt(principal, 'pharmacy.staff.manage', #pharmacyId)")
 * }</pre>
 */
public interface AuthorizationService {

  /**
   * Reports whether the user has a permission through a role that is not limited to one pharmacy.
   *
   * @param user the signed-in user
   * @param permission the permission code, for example {@code admin.users.manage}
   * @return {@code true} if allowed
   * @throws IllegalArgumentException if no role carries the permission (a typing error)
   */
  boolean can(AuthenticatedUser user, String permission);

  /**
   * Reports whether the user has a permission at a pharmacy: through a role at that pharmacy, or
   * through one that is not limited to a pharmacy.
   *
   * @param user the signed-in user
   * @param permission the permission code, for example {@code pharmacy.staff.manage}
   * @param pharmacyId the pharmacy
   * @return {@code true} if allowed
   */
  boolean canAt(AuthenticatedUser user, String permission, UUID pharmacyId);

  /**
   * Like {@link #canAt}, but throws when not allowed.
   *
   * @param user the signed-in user
   * @param permission the permission code
   * @param pharmacyId the pharmacy
   * @throws HealthRamException with {@code ACCESS_DENIED}
   */
  default void requireAt(AuthenticatedUser user, String permission, UUID pharmacyId) {
    if (!canAt(user, permission, pharmacyId)) {
      throw new HealthRamException(com.healthram.common.exception.ErrorCode.ACCESS_DENIED);
    }
  }
}
