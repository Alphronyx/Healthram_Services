/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.Gender;

/** Maps {@link Gender} to {@code ref.gender}. */
@Converter(autoApply = true)
public class GenderConverter extends LowerCaseEnumConverter<Gender> {

  /** Creates the converter. */
  public GenderConverter() {
    super(Gender.class);
  }
}
