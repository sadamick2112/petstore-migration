package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The page parameter fallback and cap (design-spec §3, ADR-0019, FR-09). */
class PageParamsTests {

  @Test
  void usesStartZeroAndCountTwoWhenAbsent() {
    assertThat(PageParams.of(null, null)).isEqualTo(new PageParams(0, 2));
  }

  @Test
  void usesTheGivenNumbers() {
    assertThat(PageParams.of("4", "3")).isEqualTo(new PageParams(4, 3));
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", " ", "abc", "-1", "1.5", "99999999999", "2x"})
  void anInvalidStartFallsBackToZero(String start) {
    assertThat(PageParams.of(start, "2").start()).isZero();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "abc", "-3", "0", "2.5", "99999999999"})
  void anInvalidCountFallsBackToTwo(String count) {
    assertThat(PageParams.of("0", count).count()).isEqualTo(2);
  }

  @ParameterizedTest
  @CsvSource({"50, 50", "51, 50", "1000, 50", "1, 1"})
  void capsTheCountAtFifty(String requested, int expected) {
    assertThat(PageParams.of("0", requested).count()).isEqualTo(expected);
  }

  @Test
  void anInvalidStartDoesNotChangeAValidCount() {
    assertThat(PageParams.of("x", "7")).isEqualTo(new PageParams(0, 7));
  }
}
