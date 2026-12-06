package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.ContactInfo;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The legacy field names of enter_order_information.jsp: {@code _a} billing, {@code _b} shipping.
 */
class OrderFormFieldsTests {

  private static Map<String, String> params(String suffix, String prefix) {
    Map<String, String> p = new HashMap<>();
    p.put("family_name" + suffix, prefix + "fam");
    p.put("given_name" + suffix, prefix + "giv");
    p.put("address_1" + suffix, prefix + "s1");
    p.put("address_2" + suffix, prefix + "s2");
    p.put("city" + suffix, prefix + "city");
    p.put("state_or_province" + suffix, prefix + "state");
    p.put("postal_code" + suffix, prefix + "zip");
    p.put("country" + suffix, prefix + "country");
    p.put("email" + suffix, prefix + "mail");
    p.put("telephone_number" + suffix, prefix + "tel");
    return p;
  }

  @Test
  void readsBillingFromAAndShippingFromB() {
    Map<String, String> p = params("_a", "a-");
    p.putAll(params("_b", "b-"));

    OrderForm form = OrderFormFields.read(p::get);

    assertThat(form.billTo())
        .isEqualTo(
            new ContactInfo(
                "a-fam",
                "a-giv",
                "a-s1",
                "a-s2",
                "a-city",
                "a-state",
                "a-zip",
                "a-country",
                "a-tel",
                "a-mail"));
    assertThat(form.shipTo())
        .isEqualTo(
            new ContactInfo(
                "b-fam",
                "b-giv",
                "b-s1",
                "b-s2",
                "b-city",
                "b-state",
                "b-zip",
                "b-country",
                "b-tel",
                "b-mail"));
  }

  @Test
  void aMissingParameterIsEmptyAndValuesAreTrimmed() {
    Map<String, String> p = new HashMap<>();
    p.put("family_name_a", "  Fam  ");

    OrderForm form = OrderFormFields.read(p::get);

    assertThat(form.billTo().familyName()).isEqualTo("Fam");
    assertThat(form.billTo().city()).isEmpty();
    assertThat(form.shipTo()).isEqualTo(ContactInfo.empty());
  }

  @Test
  void prefillCopiesTheAccountContactToBothBlocks() {
    ContactInfo account =
        new ContactInfo("F", "G", "S1", "S2", "C", "CA", "Z", "USA", "T", "m@x.y");

    OrderForm form = OrderFormFields.prefill(account);

    assertThat(form.billTo()).isEqualTo(account);
    assertThat(form.shipTo()).isEqualTo(account);
  }

  @Test
  void prefillKeepsTheStoredValuesAsTheyAre() {
    ContactInfo account = new ContactInfo("F", "G", "S1", "", "C", "CA", "Z", "USA", "T", "m@x.y");

    assertThat(OrderFormFields.prefill(account).billTo().state()).isEqualTo("CA");
  }
}
