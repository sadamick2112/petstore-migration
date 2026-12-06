package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import java.util.function.Function;

/**
 * The legacy HTML field names of the account forms ({@code create_customer.jsp}, {@code
 * edit_customer.jsp}; design-spec §8) mapped to and from {@link AccountForm}.
 */
final class LegacyFormFields {

  private LegacyFormFields() {}

  /** Reads a submitted form; a missing parameter is empty text, an absent checkbox is false. */
  static AccountForm read(Function<String, String> parameter) {
    ContactInfo contact =
        new ContactInfo(
            text(parameter, "family_name_a"),
            text(parameter, "given_name_a"),
            text(parameter, "address_1_a"),
            text(parameter, "address_2_a"),
            text(parameter, "city_a"),
            text(parameter, "state_or_province_a"),
            text(parameter, "postal_code_a"),
            text(parameter, "country_a"),
            text(parameter, "telephone_number_a"),
            text(parameter, "email_a"));
    return new AccountForm(
        contact,
        text(parameter, "credit_card_number"),
        text(parameter, "credit_card_type"),
        text(parameter, "credit_card_expiry_month"),
        text(parameter, "credit_card_expiry_year"),
        text(parameter, "language"),
        text(parameter, "favorite_category"),
        parameter.apply("mylist_on") != null,
        parameter.apply("banners_on") != null);
  }

  /** The edit form for a stored account: every value kept, the card number empty (FR-44). */
  static AccountForm from(CustomerView view) {
    return new AccountForm(
        view.contact(),
        "",
        view.cardType(),
        view.expiryMonth(),
        view.expiryYear(),
        view.profile().preferredLanguage(),
        view.profile().favoriteCategory(),
        view.profile().myList(),
        view.profile().banner());
  }

  private static String text(Function<String, String> parameter, String name) {
    String value = parameter.apply(name);
    return value == null ? "" : value.trim();
  }
}
