/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import com.healthram.common.util.PhoneNumbers;

/** Implements {@link ValidMobileNumber} by delegating to {@link PhoneNumbers#isValid(String)}. */
public class MobileNumberValidator implements ConstraintValidator<ValidMobileNumber, String> {

  /** {@inheritDoc} */
  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    return value == null || PhoneNumbers.isValid(value);
  }
}
