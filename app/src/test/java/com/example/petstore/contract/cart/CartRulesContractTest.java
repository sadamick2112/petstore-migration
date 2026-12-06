package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.BaseMessages;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Cart rules fixed by ADR-0020: insertion order (FR-53), the 999 cap (FR-54), unknown or
 * not-in-locale items (FR-55) and a line missing in the new locale (FR-56).
 *
 * <p>Legacy: {@code ShoppingCartLocalEJB.java:76-144} kept a HashMap (no order, AUD-48), had no cap
 * ({@code P/docroot/cart.jsp:80} maxlength 10; {@code CartHTMLAction.java:110-117}), and added
 * unknown IDs ({@code CartHTMLAction.java:91-94}, AUD-43). EST-15 has no ja-JP row ({@code
 * P/docroot/populate/Populate-UTF8.xml:882-897}); its en line is "With tail" (:886) "Manx" (:484),
 * 23.50 USD (:884). EST-1 ja list price 1951 (:562).
 */
@Tag("cart")
@Tag("deviation")
class CartRulesContractTest extends CartContract {

  CartRulesContractTest(MockMvc mvc) {
    super(mvc);
  }

  @Test
  @DisplayName("[FR-53][ADR-0020] lines keep the order in which items were first added")
  void linesKeepInsertionOrder() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-4");
    add(session, "EST-1");
    add(session, "EST-2");
    add(session, "EST-4"); // re-adding resets the quantity but not the position

    assertThat(cart(session).itemIds()).containsExactly("EST-4", "EST-1", "EST-2");
  }

  @Test
  @DisplayName("[FR-54][ADR-0020] a quantity above 999 is rejected and the line is unchanged")
  void quantityAbove999IsRejected() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    cartDo(session, "action", "update", "itemQuantity_EST-1", "7").andExpect(status().isFound());

    // design-spec §2: "cart with a field message" (re-rendered, not redirected).
    String html =
        Pages.body(
            cartDo(session, "action", "update", "itemQuantity_EST-1", "1000")
                .andExpect(status().isOk())
                .andReturn());

    // ADR-0016 addendum: the field message is the English base text (design-spec §8 key).
    assertThat(Pages.text(html)).contains(BaseMessages.get("cart.quantity.max"));

    assertThat(cart(session).quantities()).containsEntry("EST-1", "7");
  }

  @Test
  @DisplayName("[FR-54][ADR-0020] a quantity of 999 is accepted")
  void quantity999IsAccepted() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");

    cartDo(session, "action", "update", "itemQuantity_EST-1", "999").andExpect(status().isFound());

    assertThat(cart(session).quantities()).containsEntry("EST-1", "999");
  }

  @Test
  @DisplayName("[FR-55][ADR-0020] adding an unknown item returns the 404 page and changes nothing")
  void unknownItemIs404() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");

    String html =
        Pages.body(
            cartDo(session, "action", "purchase", "itemId", "EST-999")
                .andExpect(status().isNotFound())
                .andReturn());

    // The localized 404 page (design-spec §10): en banner text (P/docroot/banner.jsp:62).
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "banner.cart_link"));
    assertThat(cart(session).itemIds()).containsExactly("EST-1");
  }

  @Test
  @DisplayName("[FR-55][ADR-0020] adding an item not in the locale returns the 404 page")
  void itemNotInLocaleIs404() throws Exception {
    MockHttpSession session = sessionIn("ja_JP");
    add(session, "EST-1");

    String html =
        Pages.body(
            cartDo(session, "action", "purchase", "itemId", "EST-15")
                .andExpect(status().isNotFound())
                .andReturn());

    // ja banner text (P/docroot/ja/banner.jsp:63).
    assertThat(Pages.text(html)).contains(LegacyText.get("ja_JP", "banner.cart_link"));
    assertThat(cart(session).itemIds()).containsExactly("EST-1");
  }

  @Test
  @DisplayName("[FR-56][ADR-0020] a line missing in the new locale stays, in en_US text, unpriced")
  void lineMissingInNewLocale() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    add(session, "EST-15");

    switchTo(session, "ja_JP");
    CartPage cart = cart(session);

    assertThat(cart.itemIds()).containsExactly("EST-1", "EST-15");
    assertThat(Pages.text(cart.html())).contains("With tail", "Manx");
    // Only EST-1 is priced (1951 JPY), and the total excludes EST-15: 1951 JPY.
    assertThat(money(cart.prices())).containsExactly("1951 JPY", "1951 JPY");
  }

  @Test
  @DisplayName("[FR-56][ADR-0020] the line is priced again after switching back")
  void lineIsPricedAgainInEnUs() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-15");
    switchTo(session, "ja_JP");
    switchTo(session, "en_US");

    assertThat(money(cart(session).prices())).containsExactly("23.5 USD", "23.5 USD");
  }
}
