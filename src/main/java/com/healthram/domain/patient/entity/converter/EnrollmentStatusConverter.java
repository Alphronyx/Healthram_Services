/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.EnrollmentStatus;

/** Maps {@link EnrollmentStatus} to {@code ref.enrollment_status}. */
@Converter(autoApply = true)
public class EnrollmentStatusConverter extends LowerCaseEnumConverter<EnrollmentStatus> {

  /** Creates the converter. */
  public EnrollmentStatusConverter() {
    super(EnrollmentStatus.class);
  }
}
