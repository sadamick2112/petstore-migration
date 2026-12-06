package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.customer.ProfileView;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The model of the account screens: values, option lists and the masked card hint (FR-44, FR-48).
 */
class AccountPageTests {

  private static final CustomerView STORED =
      new CustomerView(
          "j2ee-ja",
          new ContactInfo("富士", "政憲", "1 St", "", "東京都", "東京", "511", "日本", "555", ""),
          "****6789",
          "VISA",
          "04",
          "04",
          new ProfileView("ja_JP", "REPTILES", true, false));

  @SuppressWarnings("unchecked")
  private static List<Options.Option> options(Map<String, Object> model, String name) {
    return (List<Options.Option>) model.get(name);
  }

  @Test
  void editModelCarriesTheFormTheMaskAndTheStoredValuesAsExtraOptions() {
    AccountForm form = LegacyFormFields.from(STORED);

    Map<String, Object> model =
        AccountPage.attributes("update_customer", form, STORED, List.of("card.type.invalid"));

    assertThat(model.get("screen")).isEqualTo("update_customer");
    assertThat(model.get("form")).isSameAs(form);
    assertThat(model.get("maskedCard")).isEqualTo("****6789");
    assertThat(model.get("errorKeys")).isEqualTo(List.of("card.type.invalid"));
    assertThat(options(model, "cardTypes")).extracting(Options.Option::value).contains("VISA");
    assertThat(options(model, "years")).extracting(Options.Option::value).contains("04");
    assertThat(options(model, "states")).extracting(Options.Option::value).contains("東京");
    assertThat(options(model, "languages"))
        .filteredOn(Options.Option::selected)
        .extracting(Options.Option::value)
        .containsExactly("ja_JP");
  }

  @Test
  void aSubmittedValueIsTheSelectedOne() {
    AccountForm submitted =
        new AccountForm(
            new ContactInfo("F", "G", "1", "", "C", "Texas", "1", "Canada", "5", ""),
            "",
            "Duke Express",
            "10",
            "2003",
            "zh_CN",
            "FISH",
            false,
            false);

    Map<String, Object> model =
        AccountPage.attributes("update_customer", submitted, STORED, List.of());

    assertThat(options(model, "states"))
        .filteredOn(Options.Option::selected)
        .extracting(Options.Option::value)
        .containsExactly("Texas");
    assertThat(options(model, "months"))
        .filteredOn(Options.Option::selected)
        .extracting(Options.Option::value)
        .containsExactly("10");
  }

  @Test
  void aNewAccountHasNoMaskAndNoExtraOptions() {
    AccountForm form = CreateCustomerPrefill.NONE.initialForm();

    Map<String, Object> model = AccountPage.attributes("create_customer", form, null, List.of());

    assertThat(model.get("maskedCard")).isEqualTo("");
    assertThat(options(model, "cardTypes")).hasSize(3);
    assertThat(options(model, "states")).hasSize(3);
  }
}
