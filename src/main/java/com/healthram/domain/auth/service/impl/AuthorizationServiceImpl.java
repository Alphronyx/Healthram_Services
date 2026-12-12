/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toUnmodifiableSet;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.function.SingletonSupplier;

import com.healthram.common.security.AuthenticatedUser;
import com.healthram.domain.auth.entity.RolePermission;
import com.healthram.domain.auth.entity.UserRole;
import com.healthram.domain.auth.repository.RolePermissionRepository;
import com.healthram.domain.auth.repository.UserRoleRepository;
import com.healthram.domain.auth.service.AuthorizationService;

/**
 * Checks permissions against the user's live roles and {@code identity.role_permission}.
 *
 * <p>The role-to-permission table is reference data, changed only by deployment scripts, so it is
 * read once and kept in memory; a change to it needs a restart. The user's roles are read on every
 * check.
 */
@Service("access")
@Transactional(readOnly = true)
public class AuthorizationServiceImpl implements AuthorizationService {

  private final UserRoleRepository userRoles;
  private final SingletonSupplier<Map<String, Set<String>>> permissionsByRole;

  /**
   * Creates the service.
   *
   * @param userRoles reads live role grants
   * @param rolePermissions reads the role-to-permission table, once
   */
  public AuthorizationServiceImpl(
      UserRoleRepository userRoles, RolePermissionRepository rolePermissions) {
    this.userRoles = userRoles;
    this.permissionsByRole =
        SingletonSupplier.of(
            () ->
                rolePermissions.findAll().stream()
                    .collect(
                        groupingBy(
                            RolePermission::getRoleCode,
                            mapping(RolePermission::getPermissionCode, toUnmodifiableSet()))));
  }

  /** {@inheritDoc} */
  @Override
  public boolean can(AuthenticatedUser user, String permission) {
    return holds(user, permission, grant -> grant.getPharmacyId() == null);
  }

  /** {@inheritDoc} */
  @Override
  public boolean canAt(AuthenticatedUser user, String permission, UUID pharmacyId) {
    Objects.requireNonNull(pharmacyId, "pharmacyId");
    return holds(
        user,
        permission,
        grant -> grant.getPharmacyId() == null || grant.getPharmacyId().equals(pharmacyId));
  }

  private boolean holds(AuthenticatedUser user, String permission, Predicate<UserRole> inScope) {
    var table = permissionsByRole.obtain();
    if (table.values().stream().noneMatch(codes -> codes.contains(permission))) {
      throw new IllegalArgumentException("No role carries permission " + permission);
    }
    if (user == null) {
      return false;
    }
    return userRoles.findByUserIdAndRevokedAtIsNull(user.userId()).stream()
        .filter(inScope)
        .anyMatch(grant -> table.getOrDefault(grant.getRoleCode(), Set.of()).contains(permission));
  }
}
