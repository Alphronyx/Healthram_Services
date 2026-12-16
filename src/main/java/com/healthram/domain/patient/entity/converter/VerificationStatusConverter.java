/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.VerificationStatus;

/** Maps {@link VerificationStatus} to its lower-case text column. */
@Converter(autoApply = true)
public class VerificationStatusConverter extends LowerCaseEnumConverter<VerificationStatus> {

  /** Creates the converter. */
  public VerificationStatusConverter() {
    super(VerificationStatus.class);
  }
}
