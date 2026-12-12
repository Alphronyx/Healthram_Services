/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.enums;

import java.util.Arrays;
import java.util.Optional;

import com.healthram.common.security.Role;

/**
 * What a person does at a partner pharmacy: {@code pharmacy.staff.staff_role}, and the pharmacy
 * role ({@code identity.user_role}) that goes with it.
 */
public enum StaffPosition {
  /** Owner of the pharmacy; set when operations creates the pharmacy application. */
  OWNER("owner", Role.PHARMACY_OWNER),
  /** Registered pharmacist who dispenses and signs accuracy checks. */
  PHARMACIST("pharmacist", Role.PHARMACY_PHARMACIST),
  /** Counter or packing staff. */
  COUNTER("counter", Role.PHARMACY_STAFF);

  private final String dbValue;
  private final Role role;

  StaffPosition(String dbValue, Role role) {
    this.dbValue = dbValue;
    this.role = role;
  }

  /**
   * Returns the value stored in {@code pharmacy.staff.staff_role}.
   *
   * @return for example {@code counter}
   */
  public String dbValue() {
    return dbValue;
  }

  /**
   * Returns the pharmacy role granted for this position.
   *
   * @return the role
   */
  public Role role() {
    return role;
  }

  /**
   * Reports whether a pharmacy owner may add or remove people in this position.
   *
   * @return {@code false} for the owner, who changes only through operations
   */
  public boolean isManagedByOwner() {
    return this != OWNER;
  }

  /**
   * Reads a stored value.
   *
   * @param value the {@code staff_role} value
   * @return the position, or empty for values this service does not handle
   */
  public static Optional<StaffPosition> fromDb(String value) {
    return Arrays.stream(values()).filter(p -> p.dbValue.equals(value)).findFirst();
  }
}
