package com.example.petstore.order.internal;

import com.example.petstore.customer.ContactInfo;
import java.util.function.Function;

/**
 * The legacy HTML field names of {@code enter_order_information.jsp} (design-spec §8): the contact
 * names with the suffix {@code _a} for billing and {@code _b} for shipping.
 */
final class OrderFormFields {

  private OrderFormFields() {}

  /** Reads a submitted form; a missing parameter is empty text, and values are trimmed. */
  static OrderForm read(Function<String, String> parameter) {
    return new OrderForm(contact(parameter, "_a"), contact(parameter, "_b"));
  }

  /** The form for a signed-on user: billing and shipping start as the account's contact. */
  static OrderForm prefill(ContactInfo account) {
    return new OrderForm(account, account);
  }

  private static ContactInfo contact(Function<String, String> parameter, String suffix) {
    return new ContactInfo(
        text(parameter, "family_name" + suffix),
        text(parameter, "given_name" + suffix),
        text(parameter, "address_1" + suffix),
        text(parameter, "address_2" + suffix),
        text(parameter, "city" + suffix),
        text(parameter, "state_or_province" + suffix),
        text(parameter, "postal_code" + suffix),
        text(parameter, "country" + suffix),
        text(parameter, "telephone_number" + suffix),
        text(parameter, "email" + suffix));
  }

  private static String text(Function<String, String> parameter, String name) {
    String value = parameter.apply(name);
    return value == null ? "" : value.trim();
  }
}
