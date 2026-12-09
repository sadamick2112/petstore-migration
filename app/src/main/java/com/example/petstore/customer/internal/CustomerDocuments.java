package com.example.petstore.customer.internal;

import org.bson.Document;
import org.bson.types.Binary;

/**
 * The {@code customers} document of design-spec §14.1 and its {@link CustomerRecord}. The card
 * number is stored only as {@code cardNumberEnc}, encrypted by {@link CardCipher} (ADR-0013,
 * NFR-11).
 */
final class CustomerDocuments {

  static final String CARD_NUMBER_ENC = "cardNumberEnc";

  private CustomerDocuments() {}

  static Document toDocument(CustomerRecord c, CardCipher cipher) {
    return new Document("_id", c.userId())
        .append("status", c.status())
        .append("familyName", c.familyName())
        .append("givenName", c.givenName())
        .append("email", c.email())
        .append("phone", c.phone())
        .append("street1", c.street1())
        .append("street2", c.street2())
        .append("city", c.city())
        .append("state", c.state())
        .append("zip", c.zip())
        .append("country", c.country())
        .append(CARD_NUMBER_ENC, cipher.encrypt(c.cardNumber()))
        .append("cardType", c.cardType())
        .append("cardExpiry", c.cardExpiry())
        .append("preferredLanguage", c.preferredLanguage())
        .append("favoriteCategory", c.favoriteCategory())
        .append("myList", c.myList())
        .append("banner", c.banner());
  }

  static CustomerRecord toRecord(Document d, CardCipher cipher) {
    return new CustomerRecord(
        d.getString("_id"),
        d.getString("status"),
        d.getString("familyName"),
        d.getString("givenName"),
        d.getString("email"),
        d.getString("phone"),
        d.getString("street1"),
        d.getString("street2"),
        d.getString("city"),
        d.getString("state"),
        d.getString("zip"),
        d.getString("country"),
        cipher.decrypt(bytes(d.get(CARD_NUMBER_ENC))),
        d.getString("cardType"),
        d.getString("cardExpiry"),
        d.getString("preferredLanguage"),
        d.getString("favoriteCategory"),
        Boolean.TRUE.equals(d.getBoolean("myList")),
        Boolean.TRUE.equals(d.getBoolean("banner")));
  }

  /** The driver reads binary data back as {@link Binary}; a document built in memory has bytes. */
  private static byte[] bytes(Object stored) {
    return switch (stored) {
      case null -> null;
      case Binary binary -> binary.getData();
      case byte[] raw -> raw;
      default ->
          throw new IllegalStateException(
              "The stored card number is not binary data: " + stored.getClass().getSimpleName());
    };
  }
}
