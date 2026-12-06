package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import org.junit.jupiter.api.Test;

/** Mapping between the form, the entity and the view (FR-42, FR-44, FR-45, NFR-13). */
class CustomerEntityTests {

  private static AccountForm form(String card) {
    return new AccountForm(
        new ContactInfo("Fam", "Giv", "1 St", "Apt", "City", "Texas", "123", "USA", "555", "a@b.c"),
        card,
        "Duke Express",
        "10",
        "2004",
        "ja_JP",
        "FISH",
        true,
        false);
  }

  @Test
  void createsFromTheFormAndMapsBackToAView() {
    CustomerEntity entity = CustomerEntity.create("ada", form("4111 1111 1111 1111"));

    CustomerView view = entity.toView();

    assertThat(view.userId()).isEqualTo("ada");
    assertThat(view.contact().familyName()).isEqualTo("Fam");
    assertThat(view.contact().street2()).isEqualTo("Apt");
    assertThat(view.maskedCardNumber()).isEqualTo("****1111");
    assertThat(view.cardType()).isEqualTo("Duke Express");
    assertThat(view.expiryMonth()).isEqualTo("10");
    assertThat(view.expiryYear()).isEqualTo("2004");
    assertThat(view.profile().preferredLanguage()).isEqualTo("ja_JP");
    assertThat(view.profile().favoriteCategory()).isEqualTo("FISH");
    assertThat(view.profile().myList()).isTrue();
    assertThat(view.profile().banner()).isFalse();
  }

  @Test
  void newAccountsAreActive() {
    assertThat(CustomerEntity.create("ada", form("4111 1111 1111 1111")).status())
        .isEqualTo("active");
  }

  @Test
  void anEmptyCardNumberKeepsTheStoredOne() {
    CustomerEntity entity = CustomerEntity.create("ada", form("4111 1111 1111 1111"));

    entity.apply(form(""));

    assertThat(entity.toView().maskedCardNumber()).isEqualTo("****1111");
  }

  @Test
  void aNewCardNumberReplacesTheStoredOne() {
    CustomerEntity entity = CustomerEntity.create("ada", form("4111 1111 1111 1111"));

    entity.apply(form("5500-0000-0000-0004"));

    assertThat(entity.toView().maskedCardNumber()).isEqualTo("****0004");
  }

  @Test
  void applyReplacesTheOtherFields() {
    CustomerEntity entity = CustomerEntity.create("ada", form("4111 1111 1111 1111"));
    AccountForm changed =
        new AccountForm(
            new ContactInfo("New", "Giv", "2 St", "", "Town", "New York", "9", "", "1", ""),
            "",
            "Meow Card",
            "01",
            "2001",
            "zh_CN",
            "CATS",
            false,
            true);

    entity.apply(changed);

    CustomerView view = entity.toView();
    assertThat(view.contact().familyName()).isEqualTo("New");
    assertThat(view.cardType()).isEqualTo("Meow Card");
    assertThat(view.expiryYear()).isEqualTo("2001");
    assertThat(view.profile().preferredLanguage()).isEqualTo("zh_CN");
    assertThat(view.profile().banner()).isTrue();
  }

  @Test
  void aStoredExpiryWithoutASlashHasNoYear() {
    CustomerEntity entity = CustomerEntity.create("ada", form("4111 1111 1111 1111"));
    entity.setCardExpiryForTest("0404");

    assertThat(entity.toView().expiryMonth()).isEqualTo("0404");
    assertThat(entity.toView().expiryYear()).isEmpty();
  }

  @Test
  void toStringShowsNeitherTheCardNumberNorPersonalData() {
    CustomerEntity entity = CustomerEntity.create("ada", form("4111 1111 1111 1111"));

    assertThat(entity.toString()).doesNotContain("4111").doesNotContain("Fam").contains("ada");
  }

  @Test
  void aNewEntityIsNewUntilPersisted() {
    CustomerEntity entity = CustomerEntity.create("ada", form("4111 1111 1111 1111"));

    assertThat(entity.isNew()).isTrue();
    assertThat(entity.getId()).isEqualTo("ada");
  }
}
