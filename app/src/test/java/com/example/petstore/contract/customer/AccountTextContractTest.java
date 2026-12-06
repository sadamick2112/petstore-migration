package com.example.petstore.contract.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-19 [account screens]: {@code create_customer}, {@code customer}, {@code update_customer} and
 * the {@code mylist} fragment show the legacy visible text of the current locale (including partly
 * English ja_JP texts, AUD-62). Expected texts: the rows of {@code contract/text/<locale>.tsv} for
 * each screen, each citing its legacy line ({@code P/docroot/create_customer.jsp}, {@code
 * customer.jsp}, {@code edit_customer.jsp}, {@code mylist.jsp}, their {@code ja/} and {@code zh/}
 * copies, {@code screendefinitions_<locale>.xml}). Each locale's demo user ({@code
 * Populate-UTF8.xml:116-200}: j2ee en_US, j2ee-ja ja_JP, j2ee-zh zh_CN, all with my-list on) signs
 * on, which sets the locale (FR-18).
 */
@Tag("customer")
@Tag("parity")
class AccountTextContractTest extends CustomerContract {

  AccountTextContractTest(MockMvc mvc) {
    super(mvc);
  }

  private static String demoUser(String locale) {
    return switch (locale) {
      case "ja_JP" -> "j2ee-ja";
      case "zh_CN" -> "j2ee-zh";
      default -> "j2ee";
    };
  }

  private String screenText(String locale, String screen) throws Exception {
    MockHttpSession session = sessionIn(locale);
    if (screen.equals("create_customer")) {
      return Pages.text(
          Pages.body(
              createUser(session, "text-" + locale, NEW_PASSWORD, NEW_PASSWORD)
                  .andExpect(status().isOk())
                  .andReturn()));
    }
    signOn(session, demoUser(locale), DEMO_PASSWORD);
    String path =
        switch (screen) {
          case "customer" -> "/customer.screen";
          case "update_customer" -> "/update_customer.screen";
          case "mylist" -> "/main.screen";
          default -> throw new IllegalArgumentException(screen);
        };
    return Pages.text(page(get(path).session(session), status().isOk()));
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-19] each account screen shows its legacy text")
  @CsvSource({
    "en_US, create_customer", "en_US, customer", "en_US, update_customer", "en_US, mylist",
    "ja_JP, create_customer", "ja_JP, customer", "ja_JP, update_customer", "ja_JP, mylist",
    "zh_CN, create_customer", "zh_CN, customer", "zh_CN, update_customer", "zh_CN, mylist"
  })
  void screenShowsLegacyText(String locale, String screen) throws Exception {
    String text = screenText(locale, screen);

    Map<String, String> expected = LegacyText.screen(locale, screen);
    assertThat(expected).isNotEmpty();
    expected.forEach((key, value) -> assertThat(text).as(key).contains(value));
  }
}
