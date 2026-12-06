package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Cart behavior kept from legacy (FR-15, FR-49, FR-50, FR-51).
 *
 * <p>Legacy: {@code ShoppingCartLocalEJB.java:96-144} (add resets to 1, update, remove, subtotal,
 * count), {@code CartHTMLAction.java:91-121}, {@code P/docroot/cart.jsp:42-108}, {@code
 * ChangeLocaleHTMLAction.java:68-84} and {@code ChangeLocaleEJBAction.java:62-66} (cart locale).
 * List prices: {@code P/docroot/populate/Populate-UTF8.xml} EST-1 en 16.50 (:554), ja 1951 (:562),
 * zh 142 (:570); EST-4 en 18.50 (:629), ja 1323 (:636), zh 157 (:643). Totals are worked out by
 * hand from those values.
 */
@Tag("cart")
@Tag("parity")
class CartContractTest extends CartContract {

  CartContractTest(MockMvc mvc) {
    super(mvc);
  }

  @Test
  @DisplayName("[FR-49] purchase adds the item with quantity 1")
  void purchaseAddsWithQuantityOne() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");

    CartPage cart = cart(session);
    assertThat(cart.itemIds()).containsExactly("EST-1");
    assertThat(cart.quantities()).containsEntry("EST-1", "1");
  }

  @Test
  @DisplayName("[FR-49] adding an item again resets its quantity to 1")
  void addingAgainResetsToOne() throws Exception {
    // ShoppingCartLocalEJB.java:111-113 puts quantity 1 again (AUD-42 Preserve).
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    cartDo(session, "action", "update", "itemQuantity_EST-1", "5").andExpect(status().isFound());
    assertThat(cart(session).quantities()).containsEntry("EST-1", "5");

    add(session, "EST-1");

    assertThat(cart(session).quantities()).containsExactly(Map.entry("EST-1", "1"));
  }

  @Test
  @DisplayName("[FR-50] remove deletes the line")
  void removeDeletesTheLine() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    add(session, "EST-4");

    cartDo(session, "action", "remove", "itemId", "EST-1").andExpect(status().isFound());

    assertThat(cart(session).itemIds()).containsExactly("EST-4");
  }

  @Test
  @DisplayName("[FR-50] update sets each line's quantity")
  void updateSetsQuantities() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    add(session, "EST-4");

    cartDo(session, "action", "update", "itemQuantity_EST-1", "3", "itemQuantity_EST-4", "2")
        .andExpect(status().isFound());

    assertThat(cart(session).quantities()).containsEntry("EST-1", "3").containsEntry("EST-4", "2");
  }

  @ParameterizedTest(name = "quantity \"{0}\"")
  @DisplayName("[FR-50] update with 0, a negative or a non-numeric quantity removes the line")
  @CsvSource({"0", "-2", "abc"})
  void updateRemovesOnBadQuantity(String quantity) throws Exception {
    // CartHTMLAction.java:99-121: a quantity <= 0 or a NumberFormatException removes the item.
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    add(session, "EST-4");

    cartDo(session, "action", "update", "itemQuantity_EST-1", quantity, "itemQuantity_EST-4", "1")
        .andExpect(status().isFound());

    assertThat(cart(session).itemIds()).containsExactly("EST-4");
  }

  @Test
  @DisplayName("[FR-51] cart.screen shows lines with list price, the total and Check Out")
  void cartShowsLinesTotalAndCheckOut() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    add(session, "EST-4");
    cartDo(session, "action", "update", "itemQuantity_EST-1", "2", "itemQuantity_EST-4", "1")
        .andExpect(status().isFound());

    CartPage cart = cart(session);
    // cart.jsp:71-90 line price (list price, AUD-46), then the total (cart.jsp:94):
    // 2 x 16.50 + 1 x 18.50 = 51.50 USD.
    assertThat(money(cart.prices())).containsExactly("16.5 USD", "18.5 USD", "51.5 USD");
    assertThat(cart.itemIds()).containsExactly("EST-1", "EST-4");
    assertThat(Pages.text(cart.html()))
        .contains(LegacyText.get("en_US", "cart.total"))
        .contains(LegacyText.get("en_US", "cart.checkout"));
    // cart.jsp:106-108: Check Out links to enter_order_information.screen.
    assertThat(Pages.links(cart.html(), "enter_order_information.screen")).isNotEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-51] the total is in the locale's currency")
  @CsvSource({"ja_JP, 1951, 1323, 5225, JPY", "zh_CN, 142, 157, 441, CNY"})
  void totalInLocaleCurrency(String locale, String est1, String est4, String total, String ccy)
      throws Exception {
    // ja: 2 x 1951 + 1323 = 5225; zh: 2 x 142 + 157 = 441.
    MockHttpSession session = sessionIn(locale);
    add(session, "EST-1");
    add(session, "EST-4");
    cartDo(session, "action", "update", "itemQuantity_EST-1", "2", "itemQuantity_EST-4", "1")
        .andExpect(status().isFound());

    assertThat(money(cart(session).prices()))
        .containsExactly(money(est1, ccy), money(est4, ccy), money(total, ccy));
  }

  @Test
  @DisplayName("[FR-51] an empty cart shows the empty message")
  void emptyCartMessage() throws Exception {
    CartPage cart = cart(sessionIn("en_US"));

    assertThat(cart.itemIds()).isEmpty();
    assertThat(Pages.text(cart.html())).contains(LegacyText.get("en_US", "cart.empty"));
  }

  @Test
  @DisplayName("[FR-15] switching the locale re-prices the cart")
  void localeSwitchRepricesTheCart() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    assertThat(money(cart(session).prices())).containsExactly("16.5 USD", "16.5 USD");

    switchTo(session, "ja_JP");
    assertThat(money(cart(session).prices())).containsExactly("1951 JPY", "1951 JPY");

    switchTo(session, "zh_CN");
    assertThat(money(cart(session).prices())).containsExactly("142 CNY", "142 CNY");
  }
}
