package com.example.petstore.order;

/** Bill-to or ship-to contact of an order. {@code toString} prints no field (NFR-13). */
public record OrderContact(
    String familyName,
    String givenName,
    String street1,
    String street2,
    String city,
    String state,
    String zip,
    String country,
    String email,
    String phone) {

  @Override
  public String toString() {
    return "OrderContact[redacted]";
  }
}
