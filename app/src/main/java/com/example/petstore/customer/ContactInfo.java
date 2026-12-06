package com.example.petstore.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Contact and address of an account (design-spec §4 {@code ContactInfo}); the same shape is used
 * for billing and shipping in {@code order}. The messages are keys of the message bundle
 * (ADR-0016). Street 2, country and e-mail are optional.
 */
public record ContactInfo(
    @NotBlank(message = "contact.familyName.required") String familyName,
    @NotBlank(message = "contact.givenName.required") String givenName,
    @NotBlank(message = "contact.street1.required") String street1,
    String street2,
    @NotBlank(message = "contact.city.required") String city,
    @NotBlank(message = "contact.state.required") String state,
    @NotBlank(message = "contact.zip.required") String zip,
    String country,
    @NotBlank(message = "contact.phone.required") String phone,
    @Email(message = "contact.email.format") String email) {

  /** A contact with every field empty, so forms and templates never meet a null. */
  public static ContactInfo empty() {
    return new ContactInfo("", "", "", "", "", "", "", "", "", "");
  }
}
