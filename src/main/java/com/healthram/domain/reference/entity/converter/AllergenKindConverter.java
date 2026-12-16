/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.reference.enums.AllergenKind;

/** Maps {@link AllergenKind} to the {@code kind} text columns of allergens and allergies. */
@Converter(autoApply = true)
public class AllergenKindConverter extends LowerCaseEnumConverter<AllergenKind> {

  /** Creates the converter. */
  public AllergenKindConverter() {
    super(AllergenKind.class);
  }
}
