package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-19 [cart screen]: {@code cart.screen} shows the legacy visible text of the current locale
 * (including the English ja_JP title "Cart", AUD-62), empty and with a line, with the layout
 * fragments. Expected texts: the {@code cart.*}, {@code banner.*} (except {@code banner.sign_out},
 * signed-on only), {@code sidebar.*} and {@code footer.*} rows of {@code
 * contract/text/<locale>.tsv}, each citing its legacy line ({@code P/docroot/cart.jsp}, {@code
 * ja/cart.jsp}, {@code zh/cart.jsp}, {@code screendefinitions_<locale>.xml:56}).
 */
@Tag("cart")
@Tag("parity")
class CartTextContractTest extends CartContract {

  CartTextContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-19] cart.screen shows its legacy text")
  @CsvSource({"en_US", "ja_JP", "zh_CN"})
  void cartScreenShowsLegacyText(String locale) throws Exception {
    MockHttpSession session = sessionIn(locale);
    String empty = Pages.text(page(get("/cart.screen").session(session), status().isOk()));
    add(session, "EST-1");
    String text = empty + " " + Pages.text(cart(session).html());

    Map<String, String> expected = new LinkedHashMap<>(LegacyText.screen(locale, "cart"));
    expected.putAll(LegacyText.screen(locale, "banner"));
    expected.remove("banner.sign_out");
    expected.putAll(LegacyText.screen(locale, "sidebar"));
    expected.putAll(LegacyText.screen(locale, "footer"));

    assertThat(expected).isNotEmpty();
    expected.forEach((key, value) -> assertThat(text).as(key).contains(value));
  }
}
