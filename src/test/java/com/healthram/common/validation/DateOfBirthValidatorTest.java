/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DateOfBirthValidatorTest {

  /** 18:45 UTC on 31 December 2026 is already 1 January 2027 in India. */
  private final DateOfBirthValidator validator =
      new DateOfBirthValidator(Clock.fixed(Instant.parse("2026-12-31T18:45:00Z"), ZoneOffset.UTC));

  @Test
  @DisplayName("the past 120 years are valid, counted from today in India")
  void bounds() {
    assertThat(validator.isValid(null, null)).isTrue();
    assertThat(validator.isValid(LocalDate.of(2026, 12, 31), null)).isTrue();
    assertThat(validator.isValid(LocalDate.of(2027, 1, 1), null)).isFalse();
    assertThat(validator.isValid(LocalDate.of(1907, 1, 1), null)).isTrue();
    assertThat(validator.isValid(LocalDate.of(1906, 12, 31), null)).isFalse();
  }
}
