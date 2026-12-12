/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.security;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * A role: one per persona. An account may hold several (a patient who is also a caregiver), and
 * pharmacy roles are always held <em>at</em> one pharmacy (see {@link RoleGrant}).
 *
 * <p>Mirrors the rows of {@code identity.role}. What a role may do is defined in the database
 * ({@code identity.role_permission}) and checked with {@code identity.has_permission}; Java code
 * checks permissions, not role names, except for coarse URL rules.
 *
 * <p>Each role becomes the Spring Security authority {@code ROLE_<NAME>}, for example {@code
 * ROLE_PHARMACY_OWNER}.
 */
public enum Role {

  /** Patient managing their own care. */
  PATIENT(Realm.CONSUMER, false),
  /** Family member or carer acting for linked patients. */
  CAREGIVER(Realm.CONSUMER, false),
  /** HealthRam pharmacist who reviews prescriptions. */
  PHARMACIST(Realm.WORKFORCE, false),
  /** Owner of a partner pharmacy. */
  PHARMACY_OWNER(Realm.WORKFORCE, true),
  /** Registered pharmacist dispensing at a partner pharmacy. */
  PHARMACY_PHARMACIST(Realm.WORKFORCE, true),
  /** Counter or packing staff at a partner pharmacy. */
  PHARMACY_STAFF(Realm.WORKFORCE, true),
  /** Customer support agent. */
  SUPPORT(Realm.WORKFORCE, false),
  /** Operations: exceptions and the pharmacy network. */
  OPS(Realm.WORKFORCE, false),
  /** Payments, refunds and payouts. */
  FINANCE(Realm.WORKFORCE, false),
  /** Audit, incidents and data protection. */
  COMPLIANCE(Realm.WORKFORCE, false),
  /** Users, roles and rule approvals. */
  ADMIN(Realm.WORKFORCE, false);

  private static final String AUTHORITY_PREFIX = "ROLE_";

  private final Realm realm;
  private final boolean scopedToPharmacy;

  Role(Realm realm, boolean scopedToPharmacy) {
    this.realm = realm;
    this.scopedToPharmacy = scopedToPharmacy;
  }

  /**
   * Returns the realm whose accounts may hold this role.
   *
   * @return the realm
   */
  public Realm realm() {
    return realm;
  }

  /**
   * Reports whether the role is always held at one pharmacy.
   *
   * @return {@code true} for the {@code PHARMACY_*} roles
   */
  public boolean isScopedToPharmacy() {
    return scopedToPharmacy;
  }

  /**
   * Returns the code used in the database and in access tokens.
   *
   * @return for example {@code pharmacy_owner}
   */
  public String code() {
    return name().toLowerCase(Locale.ROOT);
  }

  /**
   * Returns the Spring Security authority for this role.
   *
   * @return for example {@code ROLE_ADMIN}
   */
  public String authority() {
    return AUTHORITY_PREFIX + name();
  }

  /**
   * Finds a role by its code.
   *
   * @param code for example {@code support}
   * @return the role, or empty if the code is unknown
   */
  public static Optional<Role> fromCode(String code) {
    return Arrays.stream(values()).filter(role -> role.code().equals(code)).findFirst();
  }
}
