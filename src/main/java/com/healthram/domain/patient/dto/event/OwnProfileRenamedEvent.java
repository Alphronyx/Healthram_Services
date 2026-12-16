/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.event;

import java.util.UUID;

/**
 * An account holder changed the name on their own profile (screen 5.1, Edit). Published inside the
 * transaction that saves it, so that the account's name, shown on 1.15 "Welcome back" and in the
 * caregiver list of the people they manage, changes with it or not at all.
 *
 * @param accountId the account whose own profile it is
 * @param fullName the new name
 */
public record OwnProfileRenamedEvent(UUID accountId, String fullName) {

  /** Keeps the name out of logs. */
  @Override
  public String toString() {
    return "OwnProfileRenamedEvent[accountId=" + accountId + "]";
  }
}
