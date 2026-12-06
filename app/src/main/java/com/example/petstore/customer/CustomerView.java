package com.example.petstore.customer;

/**
 * A customer as the screens and other modules see it (design-spec §1). The card number is only ever
 * the masked form {@code ****1234} (FR-44, ADR-0013).
 *
 * @param userId the sign-on user name
 * @param contact contact and address
 * @param maskedCardNumber {@code ****} and the last four digits, or empty
 * @param cardType the stored card type
 * @param expiryMonth the part of the stored expiry before the {@code /}
 * @param expiryYear the part after it
 * @param profile language, favourite category and preferences
 */
public record CustomerView(
    String userId,
    ContactInfo contact,
    String maskedCardNumber,
    String cardType,
    String expiryMonth,
    String expiryYear,
    ProfileView profile) {}
