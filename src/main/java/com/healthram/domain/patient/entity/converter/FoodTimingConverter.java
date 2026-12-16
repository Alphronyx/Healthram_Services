/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.FoodTiming;

/** Maps {@link FoodTiming} to its lower-case text column. */
@Converter(autoApply = true)
public class FoodTimingConverter extends LowerCaseEnumConverter<FoodTiming> {

  /** Creates the converter. */
  public FoodTimingConverter() {
    super(FoodTiming.class);
  }
}
