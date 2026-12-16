/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.enums;

import java.util.Arrays;
import java.util.List;

/**
 * A tab on screen 1.10: Medicine, Food or Other. A tab covers one or more {@link AllergenKind}s;
 * Medicine covers medicine groups and single medicines.
 */
public enum AllergenCategory {
  /** Medicine groups and single medicines. */
  MEDICINE,
  /** Foods. */
  FOOD,
  /** Anything else. */
  OTHER;

  /**
   * Returns the kinds listed under this tab.
   *
   * @return the kinds, never empty
   */
  public List<AllergenKind> kinds() {
    return Arrays.stream(AllergenKind.values()).filter(k -> k.category() == this).toList();
  }

  /**
   * Returns the kind recorded for text the patient typed on this tab: a typed medicine is taken to
   * be a single medicine until the pharmacist codes it.
   *
   * @return the kind
   */
  public AllergenKind typedKind() {
    return switch (this) {
      case MEDICINE -> AllergenKind.DRUG;
      case FOOD -> AllergenKind.FOOD;
      case OTHER -> AllergenKind.OTHER;
    };
  }
}
