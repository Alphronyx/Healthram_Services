/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.auth.entity.UserRole;

/** Reads and writes {@code identity.user_role}. */
public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

  /**
   * Lists the live (not revoked) role grants of an account.
   *
   * @param userId the account
   * @return the grants
   */
  List<UserRole> findByUserIdAndRevokedAtIsNull(UUID userId);

  /**
   * Returns the live grants of several accounts, for listing pages.
   *
   * @param userIds the accounts
   * @return their live grants
   */
  List<UserRole> findByUserIdInAndRevokedAtIsNull(Collection<UUID> userIds);
}
