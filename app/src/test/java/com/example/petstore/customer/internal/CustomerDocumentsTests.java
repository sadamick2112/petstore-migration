package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.Test;

/** The {@code customers} document of design-spec §14.1, with the card number encrypted (NFR-11). */
class CustomerDocumentsTests {

  private static final byte[] KEY = new byte[CardKey.LENGTH];
  private final CardCipher cipher = new CardCipher(new CardKey(KEY), length -> new byte[length]);

  private static CustomerRecord record(String card) {
    return new CustomerRecord(
        "doc1",
        "active",
        "Fam",
        "Giv",
        "a@b.c",
        "555",
        "1 St",
        null,
        "City",
        "Texas",
        "123",
        "USA",
        card,
        "Duke Express",
        "10/2004",
        "en_US",
        "FISH",
        true,
        false);
  }

  @Test
  void writesEveryFieldUnderTheDesignSpecNames() {
    Document document = CustomerDocuments.toDocument(record("4111 1111 1111 1111"), cipher);

    assertThat(document.keySet())
        .containsExactly(
            "_id",
            "status",
            "familyName",
            "givenName",
            "email",
            "phone",
            "street1",
            "street2",
            "city",
            "state",
            "zip",
            "country",
            "cardNumberEnc",
            "cardType",
            "cardExpiry",
            "preferredLanguage",
            "favoriteCategory",
            "myList",
            "banner");
    assertThat(document.getString("_id")).isEqualTo("doc1");
    assertThat(document.getBoolean("myList")).isTrue();
    assertThat(document.get("street2")).isNull();
  }

  @Test
  void theCardNumberIsStoredEncrypted() {
    Document document = CustomerDocuments.toDocument(record("4111 1111 1111 1111"), cipher);

    byte[] stored = (byte[]) document.get("cardNumberEnc");
    assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("4111");
    assertThat(cipher.decrypt(stored)).isEqualTo("4111 1111 1111 1111");
  }

  @Test
  void readsBackTheSameRecordFromBinaryOrBytes() {
    Document document = CustomerDocuments.toDocument(record("4111 1111 1111 1111"), cipher);
    Document asRead = new Document(document);
    asRead.put("cardNumberEnc", new Binary((byte[]) document.get("cardNumberEnc")));

    assertThat(CustomerDocuments.toRecord(document, cipher))
        .isEqualTo(record("4111 1111 1111 1111"));
    assertThat(CustomerDocuments.toRecord(asRead, cipher)).isEqualTo(record("4111 1111 1111 1111"));
  }

  @Test
  void noCardNumberIsNoField() {
    Document document = CustomerDocuments.toDocument(record(null), cipher);

    assertThat(document.get("cardNumberEnc")).isNull();
    assertThat(CustomerDocuments.toRecord(document, cipher).cardNumber()).isNull();
  }
}
