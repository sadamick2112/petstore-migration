package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

/** The labeled demo customers of {@code db/seed/demo-accounts.yml} (Populate-UTF8.xml:86-203). */
class DemoCustomersTests {

  private final List<DemoCustomers.DemoCustomer> customers =
      DemoCustomers.customers(new ClassPathResource("db/seed/demo-accounts.yml"));

  @Test
  void hasTheFourLegacyCustomers() {
    assertThat(customers)
        .extracting(DemoCustomers.DemoCustomer::username)
        .containsExactly("shopper", "j2ee", "j2ee-ja", "j2ee-zh");
  }

  @Test
  void j2eeKeepsTheLegacyValuesIncludingThoseOutsideTheLists() {
    DemoCustomers.DemoCustomer j2ee = customers.get(1);

    assertThat(j2ee.familyName()).isEqualTo("ABC");
    assertThat(j2ee.street2()).isEqualTo("Unit 555");
    assertThat(j2ee.state()).isEqualTo("CA");
    assertThat(j2ee.zip()).isEqualTo("94303");
    assertThat(j2ee.cardNumber()).isEqualTo("123456789");
    assertThat(j2ee.cardType()).isEqualTo("Meow Card");
    assertThat(j2ee.cardExpiry()).isEqualTo("04/04");
    assertThat(j2ee.preferredLanguage()).isEqualTo("en_US");
    assertThat(j2ee.favoriteCategory()).isEqualTo("REPTILES");
    assertThat(j2ee.myList()).isTrue();
    assertThat(j2ee.banner()).isFalse();
  }

  @Test
  void theJapaneseAndChineseCustomersKeepTheirTextAndLanguage() {
    assertThat(customers.get(2).familyName()).isEqualTo("富士");
    assertThat(customers.get(2).preferredLanguage()).isEqualTo("ja_JP");
    assertThat(customers.get(2).cardType()).isEqualTo("VISA");
    assertThat(customers.get(3).city()).isEqualTo("北京市");
    assertThat(customers.get(3).preferredLanguage()).isEqualTo("zh_CN");
  }

  @Test
  void toStringHidesTheCardNumber() {
    assertThat(customers.get(1).toString()).doesNotContain("123456789");
  }

  @Test
  void aFileWithoutCustomersIsAnError() {
    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> DemoCustomers.customers(new ByteArrayResource("users: []".getBytes())))
        .isInstanceOf(IllegalStateException.class);
  }
}
