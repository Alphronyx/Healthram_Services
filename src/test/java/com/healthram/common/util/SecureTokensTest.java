/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;

import org.junit.jupiter.api.Test;

class SecureTokensTest {

  @Test
  void randomTokenHas256BitsAndIsUrlSafe() {
    var token = SecureTokens.randomToken(32);
    assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
  }

  @Test
  void randomTokensDoNotRepeat() {
    var seen = new HashSet<String>();
    for (int i = 0; i < 1000; i++) {
      assertThat(seen.add(SecureTokens.randomToken(32))).isTrue();
    }
  }

  @Test
  void randomDigitsKeepLeadingZerosAndLength() {
    for (int i = 0; i < 1000; i++) {
      assertThat(SecureTokens.randomDigits(6)).matches("\\d{6}");
    }
  }

  @Test
  void randomDigitsRejectsUnsafeLengths() {
    assertThatThrownBy(() -> SecureTokens.randomDigits(3))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void constantTimeEqualsHandlesNulls() {
    assertThat(SecureTokens.constantTimeEquals("abc", "abc")).isTrue();
    assertThat(SecureTokens.constantTimeEquals("abc", "abd")).isFalse();
    assertThat(SecureTokens.constantTimeEquals(null, "abc")).isFalse();
    assertThat(SecureTokens.constantTimeEquals("abc", null)).isFalse();
  }
}
