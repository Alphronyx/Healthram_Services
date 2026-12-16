/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.DataRequestKind;

/** Maps {@link DataRequestKind} to its lower-case text column. */
@Converter(autoApply = true)
public class DataRequestKindConverter extends LowerCaseEnumConverter<DataRequestKind> {

  /** Creates the converter. */
  public DataRequestKindConverter() {
    super(DataRequestKind.class);
  }
}
