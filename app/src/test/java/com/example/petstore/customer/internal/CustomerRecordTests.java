package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import org.junit.jupiter.api.Test;

/**
 * The plain copy of a customer that the MongoDB store reads and writes (design-spec §14.1): it
 * carries every field of {@link CustomerEntity} and never shows the card number (NFR-13).
 */
class CustomerRecordTests {

  private static AccountForm form(String card) {
    return new AccountForm(
        new ContactInfo(
            "Fam", "Giv", "1 St", "Apt 2", "City", "Texas", "123", "USA", "555", "a@b.c"),
        card,
        "Duke Express",
        "10",
        "2004",
        "ja_JP",
        "BIRDS",
        true,
        false);
  }

  @Test
  void anEntitySurvivesTheRoundTripThroughItsRecord() {
    CustomerEntity entity = CustomerEntity.create("rt1", form("4111 1111 1111 1111"));

    CustomerRecord record = entity.toRecord();
    CustomerEntity back = CustomerEntity.fromRecord(record);

    assertThat(back.toView()).isEqualTo(entity.toView());
    assertThat(back.status()).isEqualTo("active");
    assertThat(back.toRecord()).isEqualTo(record);
  }

  @Test
  void theRecordHoldsTheFieldsAsStored() {
    CustomerRecord record = CustomerEntity.create("rt2", form("4111 1111 1111 1111")).toRecord();

    assertThat(record.userId()).isEqualTo("rt2");
    assertThat(record.status()).isEqualTo("active");
    assertThat(record.familyName()).isEqualTo("Fam");
    assertThat(record.street2()).isEqualTo("Apt 2");
    assertThat(record.cardNumber()).isEqualTo("4111 1111 1111 1111");
    assertThat(record.cardExpiry()).isEqualTo("10/2004");
    assertThat(record.preferredLanguage()).isEqualTo("ja_JP");
    assertThat(record.favoriteCategory()).isEqualTo("BIRDS");
    assertThat(record.myList()).isTrue();
    assertThat(record.banner()).isFalse();
  }

  @Test
  void anUpdateOnARestoredEntityKeepsTheStoredCardWhenTheFormHasNone() {
    CustomerEntity restored =
        CustomerEntity.fromRecord(
            CustomerEntity.create("rt3", form("4111 1111 1111 1111")).toRecord());

    restored.apply(form(""));

    assertThat(restored.toRecord().cardNumber()).isEqualTo("4111 1111 1111 1111");
  }

  @Test
  void toStringShowsNoCardNumber() {
    CustomerRecord record = CustomerEntity.create("rt4", form("4111 1111 1111 1111")).toRecord();

    assertThat(record.toString()).contains("rt4").doesNotContain("4111");
  }
}
