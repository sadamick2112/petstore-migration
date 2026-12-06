package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OrderIdsTests {

  @Test
  void theIdIsThePrefixAndTheCounterWithoutPadding() {
    assertThat(OrderIds.format(1)).isEqualTo("10011");
    assertThat(OrderIds.format(2)).isEqualTo("10012");
    assertThat(OrderIds.format(10)).isEqualTo("100110");
    assertThat(OrderIds.format(123456789012L)).isEqualTo("1001123456789012");
  }
}
