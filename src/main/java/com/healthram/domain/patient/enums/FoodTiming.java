/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/** When a medicine is taken against meals (screen 1.11). Stored in {@code food_timing}. */
public enum FoodTiming {
  /** Before food. */
  BEFORE_FOOD,
  /** After food. */
  AFTER_FOOD,
  /** The patient does not know; the pharmacist asks. */
  NOT_SURE
}
