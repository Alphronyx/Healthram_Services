/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.auth.enums.OtpPurpose;

/** Maps {@link OtpPurpose} to {@code ref.otp_purpose}. */
@Converter(autoApply = true)
public class OtpPurposeConverter extends LowerCaseEnumConverter<OtpPurpose> {

  /** Creates the converter. */
  public OtpPurposeConverter() {
    super(OtpPurpose.class);
  }
}
