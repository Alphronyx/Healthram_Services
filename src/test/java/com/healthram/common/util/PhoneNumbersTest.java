/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumbersTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "9876543210",
        "09876543210",
        "919876543210",
        "+919876543210",
        "+91 98765 43210",
        "(+91) 98765-43210"
      })
  void normalizesEveryAcceptedFormToE164(String input) {
    assertThat(PhoneNumbers.normalize(input)).contains("+919876543210");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"5876543210", "987654321", "98765432101", "+449876543210", "abcdefghij"})
  void rejectsInvalidNumbers(String input) {
    assertThat(PhoneNumbers.normalize(input)).isEmpty();
    assertThat(PhoneNumbers.isValid(input)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"+919876543210"})
  void masksAllButLastFourDigits(String input) {
    assertThat(PhoneNumbers.mask(input)).isEqualTo("+91******3210");
  }
}
