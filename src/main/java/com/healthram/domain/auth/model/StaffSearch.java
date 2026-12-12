/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.util.UUID;

import com.healthram.common.security.Role;
import com.healthram.domain.auth.enums.AccountStatus;

/**
 * Filters for listing staff accounts; every filter is optional.
 *
 * @param status only accounts in this status
 * @param role only accounts holding this role
 * @param pharmacyId only accounts holding a role at this pharmacy
 * @param text part of the name or e-mail address, case ignored
 */
public record StaffSearch(AccountStatus status, Role role, UUID pharmacyId, String text) {

  /** Normalises blank text to {@code null}. */
  public StaffSearch {
    text = text == null || text.isBlank() ? null : text.strip();
  }
}
