package com.example.petstore.cart.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class QuantityTests {

  @Test
  void parsesAnInteger() {
    assertThat(Quantity.parse("3")).isEqualTo(3);
    assertThat(Quantity.parse("999")).isEqualTo(999);
    assertThat(Quantity.parse("1000")).isEqualTo(1000);
    assertThat(Quantity.parse("-2")).isEqualTo(-2);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "abc", "1.5", " 5", "99999999999", "-99999999999"})
  void nonNumericAndOverflowBecomeZero(String text) {
    // CartHTMLAction.java:110-117: a NumberFormatException (also an int overflow) means 0.
    assertThat(Quantity.parse(text)).isZero();
  }

  @Test
  void tooLargeStartsAbove999() {
    assertThat(Quantity.isTooLarge(999)).isFalse();
    assertThat(Quantity.isTooLarge(1000)).isTrue();
  }
}
