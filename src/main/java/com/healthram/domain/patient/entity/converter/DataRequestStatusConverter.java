/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.DataRequestStatus;

/** Maps {@link DataRequestStatus} to its lower-case text column. */
@Converter(autoApply = true)
public class DataRequestStatusConverter extends LowerCaseEnumConverter<DataRequestStatus> {

  /** Creates the converter. */
  public DataRequestStatusConverter() {
    super(DataRequestStatus.class);
  }
}
