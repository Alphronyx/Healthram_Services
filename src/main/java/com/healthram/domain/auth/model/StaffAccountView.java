/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.healthram.common.security.Role;
import com.healthram.common.security.RoleGrant;
import com.healthram.domain.auth.enums.AccountStatus;

/**
 * A staff account as administrators and pharmacy owners see it.
 *
 * @param id the account id
 * @param email the sign-in e-mail address
 * @param mobileE164 the mobile number, or {@code null}
 * @param displayName the name shown in the portals
 * @param status pending until the authenticator is set up; then active, or disabled
 * @param roles the live roles
 * @param authenticatorEnrolled whether an authenticator app is set up
 * @param invitationPending whether an invitation link is waiting to be used
 * @param lastLoginAt the last completed sign-in, or {@code null}
 * @param createdAt when the account was created
 */
public record StaffAccountView(
    UUID id,
    String email,
    String mobileE164,
    String displayName,
    AccountStatus status,
    Set<RoleGrant> roles,
    boolean authenticatorEnrolled,
    boolean invitationPending,
    Instant lastLoginAt,
    Instant createdAt) {

  /** Makes the role set immutable. */
  public StaffAccountView {
    roles = Set.copyOf(roles);
  }

  /**
   * Reports whether the account holds a role, at any pharmacy.
   *
   * @param role the role
   * @return {@code true} if held
   */
  public boolean holds(Role role) {
    return roles.stream().anyMatch(grant -> grant.role() == role);
  }
}
