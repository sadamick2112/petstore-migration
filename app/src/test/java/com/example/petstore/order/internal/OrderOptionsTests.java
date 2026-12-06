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
  void aLegacyStateCodeSelectsItsOption() {
    assertThat(OrderOptions.states("CA"))
        .extracting(OrderOptions.Option::selected)
        .containsExactly(true, false, false);
    assertThat(OrderOptions.states("NY"))
        .extracting(OrderOptions.Option::selected)
        .containsExactly(false, true, false);
    assertThat(OrderOptions.states("TX"))
        .extracting(OrderOptions.Option::value)
        .containsExactly("California", "New York", "Texas");
  }

  @Test
  void aValueMatchingNothingGetsAnEmptySelectedPlaceholderSoNothingIsChosenSilently() {
    for (String current : new String[] {"東京", "", null}) {
      List<OrderOptions.Option> states = OrderOptions.states(current);

      assertThat(states).hasSize(4);
      assertThat(states.get(0)).isEqualTo(new OrderOptions.Option("", null, true));
      assertThat(states.subList(1, 4))
          .extracting(OrderOptions.Option::selected)
          .containsOnly(false);
    }
  }

  @Test
  void countriesFollowTheSameRule() {
    assertThat(OrderOptions.billingCountries("日本").get(0).value()).isEmpty();
    assertThat(OrderOptions.shippingCountries("China").get(0).value()).isEmpty();
    assertThat(OrderOptions.shippingCountries("USA")).hasSize(3);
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
