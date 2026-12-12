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
 * Validates that a string is an Indian mobile number accepted by {@link
 * com.healthram.common.util.PhoneNumbers#normalize(String)}. {@code null} is valid; combine with
 * {@code @NotBlank} to make the field required.
 */
@Documented
@Constraint(validatedBy = MobileNumberValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidMobileNumber {

  /**
   * Returns the violation message.
   *
   * @return the message
   */
  String message() default "must be a valid 10-digit Indian mobile number";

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
