package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.ContactInfo;
import jakarta.validation.Validation;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The contact rules for the order form (design-spec §8, FR-62, ADR-0016). */
class OrderFormValidatorTests {

  private final OrderFormValidator validator =
      new OrderFormValidator(Validation.buildDefaultValidatorFactory().getValidator());

  private static ContactInfo valid() {
    return new ContactInfo("F", "G", "1 St", "", "City", "Texas", "75001", "USA", "555", "a@b.c");
  }

  private static ContactInfo with(ContactInfo c, String field, String value) {
    return new ContactInfo(
        field.equals("familyName") ? value : c.familyName(),
        field.equals("givenName") ? value : c.givenName(),
        field.equals("street1") ? value : c.street1(),
        c.street2(),
        field.equals("city") ? value : c.city(),
        field.equals("state") ? value : c.state(),
        field.equals("zip") ? value : c.zip(),
        field.equals("country") ? value : c.country(),
        field.equals("phone") ? value : c.phone(),
        field.equals("email") ? value : c.email());
  }

  @Test
  void aCompleteFormHasNoErrors() {
    assertThat(validator.validate(new OrderForm(valid(), valid()))).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "familyName, contact.familyName.required",
    "givenName, contact.givenName.required",
    "street1, contact.street1.required",
    "city, contact.city.required",
    "state, contact.state.required",
    "zip, contact.zip.required",
    "phone, contact.phone.required"
  })
  void eachRequiredFieldIsCheckedForBothContacts(String field, String key) {
    Map<String, String> errors =
        validator.validate(new OrderForm(with(valid(), field, ""), with(valid(), field, " ")));

    assertThat(errors).containsEntry("billTo." + field, key).containsEntry("shipTo." + field, key);
  }

  @Test
  void emailAndCountryAndStreetTwoAreOptional() {
    ContactInfo optional = with(with(valid(), "email", ""), "country", "");

    assertThat(validator.validate(new OrderForm(optional, optional))).isEmpty();
  }

  @Test
  void aBadEmailIsAFormatError() {
    Map<String, String> errors =
        validator.validate(new OrderForm(with(valid(), "email", "nope"), valid()));

    assertThat(errors).containsOnlyKeys("billTo.email").containsValue("contact.email.format");
  }

  @Test
  void theStateMustBeInTheList() {
    Map<String, String> errors =
        validator.validate(new OrderForm(with(valid(), "state", "CA"), valid()));

    assertThat(errors).containsEntry("billTo.state", "contact.state.invalid");
  }

  @Test
  void billingMayChooseChinaButShippingMayNot() {
    ContactInfo china = with(valid(), "country", "China");

    Map<String, String> errors = validator.validate(new OrderForm(china, china));

    assertThat(errors).containsOnlyKeys("shipTo.country").containsValue("contact.country.invalid");
  }

  @Test
  void aCountryOutsideTheListIsRejected() {
    Map<String, String> errors =
        validator.validate(new OrderForm(with(valid(), "country", "Mars"), valid()));

    assertThat(errors).containsEntry("billTo.country", "contact.country.invalid");
  }

  @Test
  void aMissingContactIsAllRequiredErrors() {
    Map<String, String> errors = validator.validate(new OrderForm(null, valid()));

    assertThat(errors).containsKey("billTo.familyName").doesNotContainKey("shipTo.familyName");
  }
}
