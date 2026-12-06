package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.customer.ProfileView;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The legacy HTML field names (design-spec §8, owner decision 2026-12-05). */
class LegacyFormFieldsTests {

  @Test
  void readsTheLegacyParameterNames() {
    Map<String, String> p = new HashMap<>();
    p.put("family_name_a", "F");
    p.put("given_name_a", "G");
    p.put("address_1_a", "1 St");
    p.put("address_2_a", "Unit 2");
    p.put("city_a", "City");
    p.put("state_or_province_a", "Texas");
    p.put("postal_code_a", "123");
    p.put("country_a", "Canada");
    p.put("email_a", "e@x.y");
    p.put("telephone_number_a", "555");
    p.put("credit_card_number", "4111 1111 1111 1111");
    p.put("credit_card_type", "Meow Card");
    p.put("credit_card_expiry_month", "05");
    p.put("credit_card_expiry_year", "2003");
    p.put("language", "ja_JP");
    p.put("favorite_category", "CATS");
    p.put("mylist_on", "on");

    AccountForm form = LegacyFormFields.read(p::get);

    assertThat(form.contact())
        .isEqualTo(
            new ContactInfo(
                "F", "G", "1 St", "Unit 2", "City", "Texas", "123", "Canada", "555", "e@x.y"));
    assertThat(form.cardNumber()).isEqualTo("4111 1111 1111 1111");
    assertThat(form.cardType()).isEqualTo("Meow Card");
    assertThat(form.expiryMonth()).isEqualTo("05");
    assertThat(form.expiryYear()).isEqualTo("2003");
    assertThat(form.preferredLanguage()).isEqualTo("ja_JP");
    assertThat(form.favoriteCategory()).isEqualTo("CATS");
    assertThat(form.myList()).isTrue();
    assertThat(form.banner()).isFalse();
  }

  @Test
  void missingParametersBecomeEmptyTextAndUncheckedBoxes() {
    AccountForm form = LegacyFormFields.read(name -> null);

    assertThat(form.contact()).isEqualTo(ContactInfo.empty());
    assertThat(form.cardNumber()).isEmpty();
    assertThat(form.myList()).isFalse();
    assertThat(form.banner()).isFalse();
  }

  @Test
  void textIsTrimmedButThePasswordLikeCardNumberKeepsItsSeparators() {
    Map<String, String> p =
        Map.of("family_name_a", "  F  ", "credit_card_number", " 4111-1111-1111-1111 ");

    AccountForm form = LegacyFormFields.read(p::get);

    assertThat(form.contact().familyName()).isEqualTo("F");
    assertThat(form.cardNumber()).isEqualTo("4111-1111-1111-1111");
  }

  @Test
  void theEditFormStartsFromTheStoredAccountWithAnEmptyCardNumber() {
    CustomerView view =
        new CustomerView(
            "j2ee",
            new ContactInfo(
                "ABC", "XYZ", "1 St", "Unit", "Palo Alto", "CA", "94303", "USA", "555", "a@b.c"),
            "****6789",
            "Meow Card",
            "04",
            "04",
            new ProfileView("en_US", "REPTILES", true, false));

    AccountForm form = LegacyFormFields.from(view);

    assertThat(form.cardNumber()).isEmpty();
    assertThat(form.contact()).isEqualTo(view.contact());
    assertThat(form.cardType()).isEqualTo("Meow Card");
    assertThat(form.expiryYear()).isEqualTo("04");
    assertThat(form.favoriteCategory()).isEqualTo("REPTILES");
    assertThat(form.myList()).isTrue();
    assertThat(form.banner()).isFalse();
  }
}
