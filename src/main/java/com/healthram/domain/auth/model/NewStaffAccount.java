/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.util.Objects;
import java.util.Set;

import com.healthram.common.security.Realm;
import com.healthram.common.security.RoleGrant;

/**
 * A staff account to create. It starts pending, and its owner receives an invitation link to set a
 * password and an authenticator.
 *
 * @param email the sign-in e-mail address
 * @param mobileE164 the mobile number in E.164 form, or {@code null}
 * @param displayName the name shown in the portals
 * @param languageCode the preferred language
 * @param roles the roles to grant; at least one, all of the workforce realm
 */
public record NewStaffAccount(
    String email,
    String mobileE164,
    String displayName,
    String languageCode,
    Set<RoleGrant> roles) {

  /**
   * Validates the request.
   *
   * @throws IllegalArgumentException if a value is missing or a role is not a staff role
   */
  public NewStaffAccount {
    Objects.requireNonNull(email, "email");
    Objects.requireNonNull(displayName, "displayName");
    Objects.requireNonNull(languageCode, "languageCode");
    roles = Set.copyOf(roles);
    if (roles.isEmpty()) {
      throw new IllegalArgumentException("A staff account needs at least one role");
    }
    if (roles.stream().anyMatch(grant -> grant.role().realm() != Realm.WORKFORCE)) {
      throw new IllegalArgumentException("Only workforce roles can be granted to staff");
    }
  }

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "NewStaffAccount[roles=" + roles + "]";
  }
}
