package com.example.petstore.customer.internal;

/**
 * A plain copy of every {@link CustomerEntity} field, for a store without JPA (the MongoDB spike,
 * design-spec §14.1). The card number is in clear here and is encrypted by the store; {@link
 * #toString()} shows only the user name (NFR-13).
 */
record CustomerRecord(
    String userId,
    String status,
    String familyName,
    String givenName,
    String email,
    String phone,
    String street1,
    String street2,
    String city,
    String state,
    String zip,
    String country,
    String cardNumber,
    String cardType,
    String cardExpiry,
    String preferredLanguage,
    String favoriteCategory,
    boolean myList,
    boolean banner) {

  @Override
  public String toString() {
    return "CustomerRecord[userId=" + userId + "]";
  }
}
