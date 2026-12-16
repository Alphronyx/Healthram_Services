/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.MedicineSource;

/** Maps {@link MedicineSource} to its lower-case text column. */
@Converter(autoApply = true)
public class MedicineSourceConverter extends LowerCaseEnumConverter<MedicineSource> {

  /** Creates the converter. */
  public MedicineSourceConverter() {
    super(MedicineSource.class);
  }
}
