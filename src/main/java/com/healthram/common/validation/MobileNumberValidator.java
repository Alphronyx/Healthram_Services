/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.validation;

import com.healthram.common.util.PhoneUtil;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validator implementation for {@link ValidMobileNumber}.
 *
 * <p>Delegates to {@link PhoneUtil#isValidIndianMobile(String)} for the actual check.
 */
public class MobileNumberValidator
    implements ConstraintValidator<ValidMobileNumber, String> {

  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    // Allow null – let @NotNull handle the null check separately
    if (value == null) {
      return true;
    }
    return PhoneUtil.isValidIndianMobile(value);
  }
}
