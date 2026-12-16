/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import java.util.EnumSet;
import java.util.Set;

import com.healthram.common.persistence.DbValued;

/**
 * How the account holder is related to a patient. Mirrors the check on {@code
 * patient.account_link.relationship}.
 */
public enum Relationship implements DbValued {
  /** The account holder's own record. */
  SELF,
  /** The account holder is the patient's son. */
  SON,
  /** The account holder is the patient's daughter. */
  DAUGHTER,
  /** The account holder is the patient's husband or wife. */
  SPOUSE,
  /** The account holder is the patient's parent (for children). */
  PARENT,
  /** The account holder is the patient's brother or sister. */
  SIBLING,
  /** Another family member. */
  OTHER_FAMILY,
  /** A carer who is not family. */
  CARER;

  /**
   * Returns what an account with this relationship may do for the patient (decision 4). The patient
   * keeps every right over their own record; a family member may view, order and get reminders.
   * Changing an adult's consents stays with the adult; a guardian manages a child's.
   *
   * @param patientIsMinor whether the patient is under 18
   * @return the scope of the account link
   */
  public Set<LinkScope> defaultScope(boolean patientIsMinor) {
    return this == SELF || patientIsMinor
        ? EnumSet.allOf(LinkScope.class)
        : EnumSet.of(LinkScope.VIEW, LinkScope.ORDER, LinkScope.RECEIVE_REMINDERS);
  }
}
