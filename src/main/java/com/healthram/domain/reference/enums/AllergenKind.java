/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.enums;

import com.healthram.common.persistence.DbValued;

/**
 * What an allergen is, as stored in {@code ref.allergen.kind} and {@code patient.allergy.kind}. The
 * app shows it as the small label under a suggestion ("medicine group", "food") in its own
 * language.
 */
public enum AllergenKind implements DbValued {
  /** A medicine group, such as Penicillins; matches every medicine in its ATC class. */
  DRUG_CLASS(AllergenCategory.MEDICINE),
  /** A single medicine, such as Amoxicillin. */
  DRUG(AllergenCategory.MEDICINE),
  /** A food, such as Peanuts. */
  FOOD(AllergenCategory.FOOD),
  /** Anything else, such as Latex. */
  OTHER(AllergenCategory.OTHER);

  private final AllergenCategory category;

  AllergenKind(AllergenCategory category) {
    this.category = category;
  }

  /**
   * Returns the tab on 1.10 this kind is listed under.
   *
   * @return the category
   */
  public AllergenCategory category() {
    return category;
  }
}
