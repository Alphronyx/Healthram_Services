/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.security;

import java.util.Locale;

/**
 * Who an account belongs to. Consumer and workforce sign-ins are separate realms with different
 * rules, and one person may hold one account in each (a pharmacist who is also a patient).
 *
 * <ul>
 *   <li>{@link #CONSUMER}: patients and caregivers; mobile number + SMS OTP.
 *   <li>{@link #WORKFORCE}: HealthRam staff and partner-pharmacy staff; e-mail or mobile, password
 *       and TOTP.
 * </ul>
 *
 * <p>Mirrors the database enum {@code ref.realm}.
 */
public enum Realm {
  /** Patients and caregivers. */
  CONSUMER,
  /** HealthRam and partner-pharmacy staff. */
  WORKFORCE;

  /**
   * Returns the database label.
   *
   * @return for example {@code consumer}
   */
  public String dbValue() {
    return name().toLowerCase(Locale.ROOT);
  }

  /**
   * Parses a database label.
   *
   * @param value the label, for example {@code workforce}
   * @return the realm
   * @throws IllegalArgumentException if the label is unknown
   */
  public static Realm fromDb(String value) {
    return valueOf(value.toUpperCase(Locale.ROOT));
  }
}
