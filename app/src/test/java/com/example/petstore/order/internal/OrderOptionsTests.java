package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class OrderOptionsTests {

  @Test
  void statesAreTheThreeLabelledByTheirCodes() {
    List<OrderOptions.Option> states = OrderOptions.states("Texas");

    assertThat(states)
        .extracting(OrderOptions.Option::value)
        .containsExactly("California", "New York", "Texas");
    assertThat(states)
        .extracting(OrderOptions.Option::labelKey)
        .containsExactly(
            "enter_order_information.state.california",
            "enter_order_information.state.new_york",
            "enter_order_information.state.texas");
    assertThat(states)
        .extracting(OrderOptions.Option::selected)
        .containsExactly(false, false, true);
  }

  @Test
  void aStoredValueOutsideTheListSelectsNothingAndAddsNothing() {
    assertThat(OrderOptions.states("CA"))
        .extracting(OrderOptions.Option::selected)
        .containsOnly(false);
    assertThat(OrderOptions.states("CA")).hasSize(3);
  }

  @Test
  void billingCountriesHaveChinaAndShippingCountriesDoNot() {
    assertThat(OrderOptions.billingCountries("USA"))
        .extracting(OrderOptions.Option::value)
        .containsExactly("USA", "Canada", "Japan", "China");
    assertThat(OrderOptions.shippingCountries("USA"))
        .extracting(OrderOptions.Option::value)
        .containsExactly("USA", "Canada", "Japan");
    assertThat(OrderOptions.billingCountries("Canada"))
        .extracting(OrderOptions.Option::selected)
        .containsExactly(false, true, false, false);
  }
}
