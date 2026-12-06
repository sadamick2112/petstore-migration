package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.AccountForm;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** The demo pre-fill of the create-customer form (create_customer.jsp:56-134, FR-31, ADR-0026). */
class CreateCustomerPrefillTests {

  private static MockEnvironment demoEnvironment(boolean enabled) {
    return new MockEnvironment()
        .withProperty("petstore.demo-prefill", String.valueOf(enabled))
        .withProperty("petstore.demo.account.given-name", "Duke")
        .withProperty("petstore.demo.account.family-name", "BluesPrints")
        .withProperty("petstore.demo.account.street1", "1234 Moon Way")
        .withProperty("petstore.demo.account.city", "Sunville")
        .withProperty("petstore.demo.account.zip", "10001")
        .withProperty("petstore.demo.account.phone", "408-555-5555")
        .withProperty("petstore.demo.account.email", "aaa@bbb.ccc")
        .withProperty("petstore.demo.account.card-number", "0100-0010-0001");
  }

  @Test
  void whenOnTheFormHoldsTheDemoValues() {
    AccountForm form = CreateCustomerPrefill.from(demoEnvironment(true)).initialForm();

    assertThat(form.contact().givenName()).isEqualTo("Duke");
    assertThat(form.contact().familyName()).isEqualTo("BluesPrints");
    assertThat(form.contact().street1()).isEqualTo("1234 Moon Way");
    assertThat(form.contact().city()).isEqualTo("Sunville");
    assertThat(form.contact().zip()).isEqualTo("10001");
    assertThat(form.contact().phone()).isEqualTo("408-555-5555");
    assertThat(form.contact().email()).isEqualTo("aaa@bbb.ccc");
    assertThat(form.cardNumber()).isEqualTo("0100-0010-0001");
  }

  @Test
  void isOffByDefaultAndInProd() {
    assertThat(
            CreateCustomerPrefill.from(new MockEnvironment()).initialForm().contact().givenName())
        .isEmpty();
    assertThat(CreateCustomerPrefill.from(demoEnvironment(false)).initialForm().cardNumber())
        .isEmpty();
  }

  @Test
  void theListsStartOnTheirFirstOptionAsABrowserWould() {
    AccountForm form = CreateCustomerPrefill.NONE.initialForm();

    assertThat(form.contact().state()).isEqualTo("California");
    assertThat(form.contact().country()).isEqualTo("USA");
    assertThat(form.cardType()).isEqualTo("Java(TM) Card");
    assertThat(form.expiryMonth()).isEqualTo("01");
    assertThat(form.expiryYear()).isEqualTo("2001");
    assertThat(form.preferredLanguage()).isEqualTo("en_US");
    assertThat(form.favoriteCategory()).isEqualTo("BIRDS");
    assertThat(form.myList()).isFalse();
    assertThat(form.banner()).isFalse();
  }

  @Test
  void toStringHidesTheDemoCardNumber() {
    assertThat(CreateCustomerPrefill.from(demoEnvironment(true)).toString())
        .doesNotContain("0100-0010-0001");
  }
}
