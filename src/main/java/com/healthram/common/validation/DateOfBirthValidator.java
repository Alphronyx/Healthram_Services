/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.validation;

import java.time.Clock;
import java.time.LocalDate;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import com.healthram.common.util.IndianTime;

/**
 * Checks {@link PlausibleDateOfBirth} against the application clock, in India time (a birthday
 * starts at midnight in India, whatever the server's zone).
 */
public class DateOfBirthValidator implements ConstraintValidator<PlausibleDateOfBirth, LocalDate> {

  /** The oldest age accepted. */
  static final int MAX_AGE_YEARS = 120;

  private final Clock clock;

  /**
   * Creates the validator; Spring supplies the clock.
   *
   * @param clock the application clock
   */
  public DateOfBirthValidator(Clock clock) {
    this.clock = clock;
  }

  /** {@inheritDoc} */
  @Override
  public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
    if (value == null) {
      return true;
    }
    var today = IndianTime.today(clock);
    return value.isBefore(today) && !value.isBefore(today.minusYears(MAX_AGE_YEARS));
  }
}
