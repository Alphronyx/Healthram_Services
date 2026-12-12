/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.reference.enums.DrugSchedule;

/** Maps {@link DrugSchedule} to {@code ref.drug_schedule}. */
@Converter(autoApply = true)
public class DrugScheduleConverter extends LowerCaseEnumConverter<DrugSchedule> {

  /** Creates the converter. */
  public DrugScheduleConverter() {
    super(DrugSchedule.class);
  }
}
