package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import org.springframework.core.env.Environment;

/**
 * The starting values of the create-customer form. Without demo pre-fill, the text fields are empty
 * and each list starts on its first option, as a browser shows it. With {@code
 * petstore.demo-prefill} on (never by default, never in {@code prod}; ADR-0026), the text fields
 * hold the demo values of {@code create_customer.jsp:56-134}, read from {@code
 * petstore.demo.account.*} (NFR-30).
 *
 * @param givenName demo first name, or empty
 * @param familyName demo last name, or empty
 * @param street1 demo street, or empty
 * @param city demo city, or empty
 * @param zip demo postal code, or empty
 * @param phone demo telephone number, or empty
 * @param email demo e-mail, or empty
 * @param cardNumber demo card number, or empty; never in {@code toString}
 */
record CreateCustomerPrefill(
    String givenName,
    String familyName,
    String street1,
    String city,
    String zip,
    String phone,
    String email,
    String cardNumber) {

  static final CreateCustomerPrefill NONE =
      new CreateCustomerPrefill("", "", "", "", "", "", "", "");

  static CreateCustomerPrefill from(Environment env) {
    if (!env.getProperty("petstore.demo-prefill", Boolean.class, false)) {
      return NONE;
    }
    String p = "petstore.demo.account.";
    return new CreateCustomerPrefill(
        env.getProperty(p + "given-name", ""),
        env.getProperty(p + "family-name", ""),
        env.getProperty(p + "street1", ""),
        env.getProperty(p + "city", ""),
        env.getProperty(p + "zip", ""),
        env.getProperty(p + "phone", ""),
        env.getProperty(p + "email", ""),
        env.getProperty(p + "card-number", ""));
  }

  AccountForm initialForm() {
    ContactInfo contact =
        new ContactInfo(
            familyName,
            givenName,
            street1,
            "",
            city,
            Options.STATES.get(0),
            zip,
            Options.COUNTRIES.get(0),
            phone,
            email);
    return new AccountForm(
        contact,
        cardNumber,
        Options.CARD_TYPES.get(0),
        Options.MONTHS.get(0),
        Options.YEARS.get(0),
        Options.LANGUAGES.get(0),
        Options.CATEGORIES.get(0),
        false,
        false);
  }

  @Override
  public String toString() {
    return "CreateCustomerPrefill[givenName=" + givenName + ", cardNumber=****]";
  }
}
