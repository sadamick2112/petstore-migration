package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-34 [cart actions]: {@code cart.do} with an action accepts POST only (GET gives 405); without
 * an action it stays a GET view of the cart; every POST needs a CSRF token (403 without).
 *
 * <p>Legacy: {@code MainServlet.java:97-106} served GET and POST alike; {@code
 * P/docroot/item.jsp:72-77} and {@code P/docroot/cart.jsp:71-77} used GET links (AUD-22). Deviation
 * (ADR-0011).
 */
@Tag("cart")
@Tag("deviation")
class CartPostOnlyContractTest extends CartContract {

  CartPostOnlyContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-34][ADR-0011] GET cart.do with an action returns 405 and changes nothing")
  @CsvSource({
    "action=purchase&itemId=EST-4",
    "action=remove&itemId=EST-1",
    "action=update&itemQuantity_EST-1=5"
  })
  void getWithActionIs405(String query) throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");

    mvc.perform(get("/cart.do?" + query).session(session).accept(MediaType.TEXT_HTML))
        .andExpect(status().isMethodNotAllowed());

    CartPage cart = cart(session);
    assertThat(cart.itemIds()).containsExactly("EST-1");
    assertThat(cart.quantities()).containsEntry("EST-1", "1");
  }

  @Test
  @DisplayName("[FR-34][ADR-0011] GET cart.do without an action shows the cart")
  void getWithoutActionShowsTheCart() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");

    String html = page(get("/cart.do").session(session), status().isOk());

    // cart.jsp:47-48 heading "Shopping Cart" (contract/text/en_US.tsv cart.heading).
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "cart.heading"));
    assertThat(Pages.links(html, "item.screen")).isNotEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-34][ADR-0011] a cart POST without the CSRF token gets 403 and changes nothing")
  @CsvSource({"purchase, EST-4", "remove, EST-1"})
  void postWithoutCsrfIs403(String action, String itemId) throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");

    mvc.perform(
            post("/cart.do")
                .param("action", action)
                .param("itemId", itemId)
                .session(session)
                .accept(MediaType.TEXT_HTML))
        .andExpect(status().isForbidden());

    assertThat(cart(session).itemIds()).containsExactly("EST-1");
  }

  @Test
  @DisplayName("[FR-34][ADR-0011] a cart POST with a wrong CSRF token gets 403")
  void postWithWrongCsrfIs403() throws Exception {
    MockHttpSession session = sessionIn("en_US");

    mvc.perform(
            post("/cart.do")
                .param("action", "purchase")
                .param("itemId", "EST-1")
                .param("_csrf", "not-the-token")
                .session(session)
                .accept(MediaType.TEXT_HTML))
        .andExpect(status().isForbidden());

    assertThat(cart(session).itemIds()).isEmpty();
  }

  @Test
  @DisplayName("[FR-34][ADR-0011][ADR-0004] a REST cart POST without X-CSRF-TOKEN gets 403")
  void restPostWithoutCsrfIs403() throws Exception {
    MockHttpSession session = sessionIn("en_US");

    mvc.perform(
            post("/api/v1/cart/items")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"itemId\":\"EST-1\"}")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isForbidden());

    assertThat(cart(session).itemIds()).isEmpty();
  }
}
