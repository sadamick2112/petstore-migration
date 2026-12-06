package com.example.petstore.order.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The option lists of the order form (design-spec §8; FR-58): states and countries, and shipping
 * without China. Unlike the account forms, a value outside the list is never added as an option:
 * legacy state codes map to their option, anything else leaves the empty option selected.
 */
final class OrderOptions {

  static final List<String> STATES = List.of("California", "New York", "Texas");
  static final List<String> BILLING_COUNTRIES = List.of("USA", "Canada", "Japan", "China");
  static final List<String> SHIPPING_COUNTRIES = List.of("USA", "Canada", "Japan");

  /** The two-letter codes the legacy seed stores, to the form's values. */
  private static final Map<String, String> STATE_CODES =
      Map.of("CA", "California", "NY", "New York", "TX", "Texas");

  private static final Map<String, String> STATE_KEYS =
      Map.of(
          "California", "enter_order_information.state.california",
          "New York", "enter_order_information.state.new_york",
          "Texas", "enter_order_information.state.texas");
  private static final Map<String, String> COUNTRY_KEYS =
      Map.of(
          "USA", "enter_order_information.country.usa",
          "Canada", "enter_order_information.country.canada",
          "Japan", "enter_order_information.country.japan",
          "China", "enter_order_information.country.china");

  /**
   * One {@code <option>}.
   *
   * @param value the submitted value
   * @param labelKey the message key of the label
   * @param selected whether it is the current value
   */
  record Option(String value, String labelKey, boolean selected) {}

  private OrderOptions() {}

  static List<Option> states(String current) {
    return options(STATES, STATE_KEYS, current);
  }

  static List<Option> billingCountries(String current) {
    return options(BILLING_COUNTRIES, COUNTRY_KEYS, current);
  }

  static List<Option> shippingCountries(String current) {
    return options(SHIPPING_COUNTRIES, COUNTRY_KEYS, current);
  }

  /**
   * The options with the current value selected. A legacy state code ({@code CA}) selects its
   * option. If nothing matches, an empty selected option comes first, so the browser does not
   * silently choose the first real one; a required field then fails validation until the user
   * picks.
   */
  private static List<Option> options(
      List<String> values, Map<String, String> keys, String current) {
    String wanted = current == null ? "" : STATE_CODES.getOrDefault(current, current);
    List<Option> options = new ArrayList<>();
    boolean selected = false;
    for (String value : values) {
      boolean match = value.equals(wanted);
      selected |= match;
      options.add(new Option(value, keys.get(value), match));
    }
    if (!selected) {
      options.add(0, new Option("", null, true));
    }
    return List.copyOf(options);
  }
}
