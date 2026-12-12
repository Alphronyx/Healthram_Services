/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.auth.enums.CredentialKind;

/** Maps {@link CredentialKind} to {@code ref.credential_kind}. */
@Converter(autoApply = true)
public class CredentialKindConverter extends LowerCaseEnumConverter<CredentialKind> {

  /** Creates the converter. */
  public CredentialKindConverter() {
    super(CredentialKind.class);
  }
}
