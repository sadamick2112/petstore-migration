package com.example.petstore.customer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * The account form never shows the card number in {@code toString} (NFR-13) and has no null
 * contact.
 */
class AccountFormTests {

  private static ContactInfo contact() {
    return new ContactInfo(
        "Family", "Given", "1 Street", "", "City", "California", "94000", "USA", "555", "a@b.c");
  }

  @Test
  void toStringDoesNotShowTheCardNumber() {
    AccountForm form =
        new AccountForm(
            contact(),
            "4111 1111 1111 1111",
            "Duke Express",
            "10",
            "2004",
            "en_US",
            "FISH",
            true,
            true);

    assertThat(form.toString()).doesNotContain("4111").contains("cardNumber=****");
  }

  @Test
  void aMissingContactBecomesAnEmptyOne() {
    AccountForm form = new AccountForm(null, "", "", "", "", "en_US", "FISH", false, false);

    assertThat(form.contact()).isEqualTo(ContactInfo.empty());
  }

  @Test
  void anEmptyContactHasNoNullFields() {
    assertThat(ContactInfo.empty())
        .isEqualTo(new ContactInfo("", "", "", "", "", "", "", "", "", ""));
  }

  @Test
  void viewToStringDoesNotShowTheFullNumberEither() {
    CustomerView view =
        new CustomerView(
            "u",
            contact(),
            "****1111",
            "Duke Express",
            "10",
            "2004",
            new ProfileView("en_US", "FISH", true, true));

    assertThat(view.toString()).contains("****1111");
  }
}
