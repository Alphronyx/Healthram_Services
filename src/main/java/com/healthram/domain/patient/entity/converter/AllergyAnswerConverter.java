/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.AllergyAnswer;

/** Maps {@link AllergyAnswer} to its lower-case text column. */
@Converter(autoApply = true)
public class AllergyAnswerConverter extends LowerCaseEnumConverter<AllergyAnswer> {

  /** Creates the converter. */
  public AllergyAnswerConverter() {
    super(AllergyAnswer.class);
  }
}
