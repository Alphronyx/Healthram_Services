/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.AddressLabel;

/** Maps {@link AddressLabel} to its lower-case text column. */
@Converter(autoApply = true)
public class AddressLabelConverter extends LowerCaseEnumConverter<AddressLabel> {

  /** Creates the converter. */
  public AddressLabelConverter() {
    super(AddressLabel.class);
  }
}
