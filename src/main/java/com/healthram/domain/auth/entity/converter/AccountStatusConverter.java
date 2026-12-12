/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.auth.enums.AccountStatus;

/** Maps {@link AccountStatus} to {@code ref.account_status}. */
@Converter(autoApply = true)
public class AccountStatusConverter extends LowerCaseEnumConverter<AccountStatus> {

  /** Creates the converter. */
  public AccountStatusConverter() {
    super(AccountStatus.class);
  }
}
