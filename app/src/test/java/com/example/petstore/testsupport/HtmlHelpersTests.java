package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.Price;
import com.example.petstore.contract.support.Prices;
import org.junit.jupiter.api.Test;

/** Unit tests for the price and CSRF helpers over rendered HTML (T-CT-BASE criterion 2). */
class HtmlHelpersTests {

  @Test
  void readsPricesInDocumentOrder() {
    // Markup of design-spec §7.
    String html =
        """
        <td><span class="price" data-amount="16.50" data-currency="USD">$16.50</span></td>
        <td><span class="price" data-amount="1850" data-currency="JPY">￥1,850</span></td>
        """;

    assertThat(Prices.in(html))
        .containsExactly(new Price("16.50", "USD"), new Price("1850", "JPY"));
  }

  @Test
  void readsPricesWhateverTheAttributeOrderAndQuotes() {
    String html =
        "<span data-currency='CNY' class=price data-amount = '18.50'>¥18.50</span>"
            + "<SPAN DATA-AMOUNT=\"0.00\" DATA-CURRENCY=\"USD\">";

    assertThat(Prices.in(html))
        .containsExactly(new Price("18.50", "CNY"), new Price("0.00", "USD"));
  }

  @Test
  void ignoresLookalikeAttributesAndReturnsNothingWithoutPrices() {
    assertThat(Prices.in("<span data-amount-x=\"1\" data-currency=\"USD\">")).isEmpty();
    assertThat(Prices.in("<p>no price</p>")).isEmpty();
  }

  @Test
  void failsWhenAPriceHasNoCurrency() {
    assertThatThrownBy(() -> Prices.in("<span data-amount=\"1.00\">"))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("data-currency");
  }

  @Test
  void readsTheCsrfTokenFromAHiddenInput() {
    String html =
        """
        <form method="post" action="/petstore/signoff.do">
          <input value="a1-b2_c3&#61;" name="_csrf" type="hidden"/>
        </form>
        """;

    assertThat(Csrf.tokenIn(html)).isEqualTo("a1-b2_c3=");
  }

  @Test
  void decodesHtmlCharacterReferencesInTheToken() {
    assertThat(Csrf.tokenIn("<input type=hidden name=_csrf value='x&amp;y&#x3D;&quot;'>"))
        .isEqualTo("x&y=\"");
  }

  @Test
  void failsWithoutACsrfInput() {
    assertThatThrownBy(() -> Csrf.tokenIn("<input type=\"hidden\" name=\"other\" value=\"v\">"))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("_csrf");
  }

  @Test
  void namesTheParameterAndHeader() {
    // design-spec §9: CSRF on, X-CSRF-TOKEN accepted; Spring Security's default parameter name.
    assertThat(Csrf.PARAMETER).isEqualTo("_csrf");
    assertThat(Csrf.HEADER).isEqualTo("X-CSRF-TOKEN");
  }
}
