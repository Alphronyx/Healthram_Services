/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * A date of birth that a living patient can have: in the past, in India time, and at most {@link
 * DateOfBirthValidator#MAX_AGE_YEARS} years ago, so that a typo such as 1858 for 1958 is caught on
 * the form. {@code null} is valid; combine with {@code @NotNull}.
 */
@Documented
@Constraint(validatedBy = DateOfBirthValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface PlausibleDateOfBirth {

  /**
   * Returns the violation message.
   *
   * @return the message
   */
  String message() default "must be a past date within the last 120 years";

  /**
   * Returns the validation groups.
   *
   * @return the groups
   */
  Class<?>[] groups() default {};

  /**
   * Returns the constraint payload.
   *
   * @return the payload
   */
  Class<? extends Payload>[] payload() default {};
}
