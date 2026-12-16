/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.PregnancyAnswer;

/** Maps {@link PregnancyAnswer} to its lower-case text column. */
@Converter(autoApply = true)
public class PregnancyAnswerConverter extends LowerCaseEnumConverter<PregnancyAnswer> {

  /** Creates the converter. */
  public PregnancyAnswerConverter() {
    super(PregnancyAnswer.class);
  }
}
