/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.pharmacy.enums.PharmacyStatus;

/** Maps {@link PharmacyStatus} to {@code ref.pharmacy_status}. */
@Converter(autoApply = true)
public class PharmacyStatusConverter extends LowerCaseEnumConverter<PharmacyStatus> {

  /** Creates the converter. */
  public PharmacyStatusConverter() {
    super(PharmacyStatus.class);
  }
}
