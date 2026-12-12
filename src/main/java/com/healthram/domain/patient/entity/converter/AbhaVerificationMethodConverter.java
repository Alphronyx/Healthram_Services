/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.AbhaVerificationMethod;

/** Maps {@link AbhaVerificationMethod} to {@code ref.abha_verification_method}. */
@Converter(autoApply = true)
public class AbhaVerificationMethodConverter
    extends LowerCaseEnumConverter<AbhaVerificationMethod> {

  /** Creates the converter. */
  public AbhaVerificationMethodConverter() {
    super(AbhaVerificationMethod.class);
  }
}
