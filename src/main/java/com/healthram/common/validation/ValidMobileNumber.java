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
 * Custom Jakarta constraint that validates an Indian 10-digit mobile number.
 *
 * <p>Accepts numbers with or without the {@code +91} / {@code 91} country code prefix.
 *
 * <p>Usage:
 *
 * <pre>{@code
 * @ValidMobileNumber
 * private String mobileNumber;
 * }</pre>
 */
@Documented
@Constraint(validatedBy = MobileNumberValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidMobileNumber {

  String message() default "Mobile number must be a valid 10-digit Indian number";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
