package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.customer.ProfileView;
import jakarta.validation.Validation;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The account rules of design-spec §8 and ADR-0016 (FR-46, FR-47, FR-48). */
class AccountValidatorTests {

  private final AccountValidator validator =
      new AccountValidator(Validation.buildDefaultValidatorFactory().getValidator());

  private static ContactInfo contact() {
    return new ContactInfo(
        "Family", "Given", "1 Street", "", "City", "California", "94000", "USA", "555", "a@b.c");
  }

  private static AccountForm form() {
    return new AccountForm(
        contact(),
        "4111 1111 1111 1111",
        "Duke Express",
        "10",
        "2004",
        "en_US",
        "FISH",
        true,
        true);
  }

  /** A stored account whose state, country, card type and expiry are outside every list. */
  private static CustomerView stored() {
    return new CustomerView(
        "j2ee",
        new ContactInfo("ABC", "XYZ", "1 St", "", "Palo Alto", "CA", "94303", "Etc", "555", ""),
        "****6789",
        "VISA",
        "04",
        "04",
        new ProfileView("en_US", "REPTILES", true, false));
  }

  private static AccountForm with(
      ContactInfo contact, String card, String type, String month, String year) {
    return new AccountForm(contact, card, type, month, year, "en_US", "FISH", true, true);
  }

  @Test
  void aValidFormHasNoErrors() {
    assertThat(validator.validate(form(), null)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "contact.familyName, contact.familyName.required",
    "contact.givenName, contact.givenName.required",
    "contact.street1, contact.street1.required",
    "contact.city, contact.city.required",
    "contact.state, contact.state.required",
    "contact.zip, contact.zip.required",
    "contact.phone, contact.phone.required"
  })
  void eachRequiredContactFieldIsChecked(String path, String key) {
    ContactInfo c = contact();
    ContactInfo blank =
        switch (path) {
          case "contact.familyName" ->
              new ContactInfo(
                  "",
                  c.givenName(),
                  c.street1(),
                  "",
                  c.city(),
                  c.state(),
                  c.zip(),
                  c.country(),
                  c.phone(),
                  c.email());
          case "contact.givenName" ->
              new ContactInfo(
                  c.familyName(),
                  "  ",
                  c.street1(),
                  "",
                  c.city(),
                  c.state(),
                  c.zip(),
                  c.country(),
                  c.phone(),
                  c.email());
          case "contact.street1" ->
              new ContactInfo(
                  c.familyName(),
                  c.givenName(),
                  "",
                  "",
                  c.city(),
                  c.state(),
                  c.zip(),
                  c.country(),
                  c.phone(),
                  c.email());
          case "contact.city" ->
              new ContactInfo(
                  c.familyName(),
                  c.givenName(),
                  c.street1(),
                  "",
                  "",
                  c.state(),
                  c.zip(),
                  c.country(),
                  c.phone(),
                  c.email());
          case "contact.state" ->
              new ContactInfo(
                  c.familyName(),
                  c.givenName(),
                  c.street1(),
                  "",
                  c.city(),
                  "",
                  c.zip(),
                  c.country(),
                  c.phone(),
                  c.email());
          case "contact.zip" ->
              new ContactInfo(
                  c.familyName(),
                  c.givenName(),
                  c.street1(),
                  "",
                  c.city(),
                  c.state(),
                  "",
                  c.country(),
                  c.phone(),
                  c.email());
          default ->
              new ContactInfo(
                  c.familyName(),
                  c.givenName(),
                  c.street1(),
                  "",
                  c.city(),
                  c.state(),
                  c.zip(),
                  c.country(),
                  "",
                  c.email());
        };

    assertThat(
            validator.validate(
                with(blank, "4111 1111 1111 1111", "Duke Express", "10", "2004"), null))
        .containsExactly(Map.entry(path, key));
  }

  @Test
  void streetTwoCountryAndEmailAreOptional() {
    ContactInfo c = new ContactInfo("F", "G", "1 St", "", "City", "Texas", "1", "", "5", "");

    assertThat(
            validator.validate(with(c, "4111 1111 1111 1111", "Duke Express", "10", "2004"), null))
        .isEmpty();
  }

  @Test
  void anEmailThatIsPresentMustLookLikeOne() {
    ContactInfo c =
        new ContactInfo("F", "G", "1 St", "", "City", "Texas", "1", "USA", "5", "not-an-email");

    assertThat(
            validator.validate(with(c, "4111 1111 1111 1111", "Duke Express", "10", "2004"), null))
        .containsExactly(Map.entry("contact.email", "contact.email.format"));
  }

  @Test
  void stateAndCountryMustBeInTheListWhenCreating() {
    ContactInfo c = new ContactInfo("F", "G", "1 St", "", "City", "CA", "1", "France", "5", "");

    assertThat(
            validator.validate(with(c, "4111 1111 1111 1111", "Duke Express", "10", "2004"), null))
        .containsEntry("contact.state", "contact.state.invalid")
        .containsEntry("contact.country", "contact.country.invalid");
  }

  @Test
  void aStoredStateAndCountryAreAcceptedUnchangedOnEdit() {
    ContactInfo c = new ContactInfo("F", "G", "1 St", "", "City", "CA", "1", "Etc", "5", "");

    assertThat(validator.validate(with(c, "", "VISA", "04", "04"), stored())).isEmpty();
  }

  @Test
  void aStoredValueDoesNotMakeOtherOutsideValuesValid() {
    ContactInfo c = new ContactInfo("F", "G", "1 St", "", "City", "Ohio", "1", "USA", "5", "");

    assertThat(validator.validate(with(c, "", "Platinum Card", "13", "2010"), stored()))
        .containsOnlyKeys("contact.state", "cardType", "expiryMonth", "expiryYear");
  }

  @Test
  void theCardNumberIsRequiredOnCreateButEmptyKeepsOnEdit() {
    assertThat(validator.validate(with(contact(), "", "Duke Express", "10", "2004"), null))
        .containsExactly(Map.entry("cardNumber", "card.number.required"));
    assertThat(validator.validate(with(contact(), "", "Duke Express", "10", "2004"), stored()))
        .isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"12ab-34cd-56ef", "1234", "12345678901234567890"})
  void aCardNumberOfTheWrongFormatIsRejected(String number) {
    assertThat(validator.validate(with(contact(), number, "Duke Express", "10", "2004"), stored()))
        .containsExactly(Map.entry("cardNumber", "card.number.format"));
  }

  @ParameterizedTest
  @CsvSource({
    "Platinum Card, 10, 2004, cardType, card.type.invalid",
    "Duke Express, 13, 2004, expiryMonth, card.expiryMonth.invalid",
    "Duke Express, 10, 2010, expiryYear, card.expiryYear.invalid"
  })
  void cardTypeMonthAndYearMustBeInTheLists(
      String type, String month, String year, String field, String key) {
    assertThat(validator.validate(with(contact(), "4111 1111 1111 1111", type, month, year), null))
        .containsExactly(Map.entry(field, key));
  }

  @Test
  void aMissingCardTypeMonthOrYearIsInvalidToo() {
    assertThat(validator.validate(with(contact(), "4111 1111 1111 1111", null, null, null), null))
        .containsOnlyKeys("cardType", "expiryMonth", "expiryYear");
  }

  @Test
  void languageAndFavouriteCategoryMustBeInTheLists() {
    AccountForm bad =
        new AccountForm(
            contact(),
            "4111 1111 1111 1111",
            "Duke Express",
            "10",
            "2004",
            "fr_FR",
            "SNAKES",
            false,
            false);

    assertThat(validator.validate(bad, null))
        .containsEntry("preferredLanguage", "profile.language.invalid")
        .containsEntry("favoriteCategory", "profile.favoriteCategory.invalid");
  }
}
