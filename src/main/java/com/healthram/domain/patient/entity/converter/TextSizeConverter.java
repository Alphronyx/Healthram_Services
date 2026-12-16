/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.TextSize;

/** Maps {@link TextSize} to its lower-case text column. */
@Converter(autoApply = true)
public class TextSizeConverter extends LowerCaseEnumConverter<TextSize> {

  /** Creates the converter. */
  public TextSizeConverter() {
    super(TextSize.class);
  }
}
