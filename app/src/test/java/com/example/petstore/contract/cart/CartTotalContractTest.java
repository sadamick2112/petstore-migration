package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Price;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-57 [cart total]: the cart total is one BigDecimal calculation at the currency scale.
 *
 * <p>Legacy summed {@code float}s ({@code ShoppingCartLocalEJB.java:133-144}, AUD-45). Deviation
 * (ADR-0017; design-spec §7: amounts are scaled to {@code Currency.getDefaultFractionDigits()} and
 * {@code data-amount} is {@code toPlainString()}). Prices: EST-1 en 16.50 (:554), ja 1951 (:562),
 * zh 142 (:570); EST-13 en 12.50 (:836), ja 1850 (:843), zh 160 (:851) in {@code
 * P/docroot/populate/Populate-UTF8.xml}. Totals by hand: 3 x EST-1 + 7 x EST-13.
 */
@Tag("cart")
@Tag("deviation")
class CartTotalContractTest extends CartContract {

  CartTotalContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-57][ADR-0017] the cart total is exact at the currency scale")
  @CsvSource({
    // 3 x 16.50 + 7 x 12.50 = 49.50 + 87.50 = 137.00; USD has 2 fraction digits.
    "en_US, 137.00, USD",
    // 3 x 1951 + 7 x 1850 = 5853 + 12950 = 18803; JPY has 0 fraction digits.
    "ja_JP, 18803, JPY",
    // 3 x 142 + 7 x 160 = 426 + 1120 = 1546; CNY has 2 fraction digits.
    "zh_CN, 1546.00, CNY"
  })
  void totalIsExactAtCurrencyScale(String locale, String total, String currency) throws Exception {
    MockHttpSession session = sessionIn(locale);
    add(session, "EST-1");
    add(session, "EST-13");
    cartDo(session, "action", "update", "itemQuantity_EST-1", "3", "itemQuantity_EST-13", "7")
        .andExpect(status().isFound());

    List<Price> prices = cart(session).prices();
    assertThat(prices).last().isEqualTo(new Price(total, currency));
  }
}
