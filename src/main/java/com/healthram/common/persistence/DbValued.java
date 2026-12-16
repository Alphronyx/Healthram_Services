/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.persistence;

import java.util.Locale;

/**
 * An enum stored in a {@code text} column or checked list as its lower-case name, for example
 * {@code OTHER_FAMILY} as {@code other_family}. Implemented by enums, whose {@link #name()} it
 * uses.
 */
public interface DbValued {

  /**
   * Returns the enum constant's name; provided by {@link Enum}.
   *
   * @return the name
   */
  String name();

  /**
   * Returns the value stored in the database.
   *
   * @return the lower-case name
   */
  default String dbValue() {
    return name().toLowerCase(Locale.ROOT);
  }
}
