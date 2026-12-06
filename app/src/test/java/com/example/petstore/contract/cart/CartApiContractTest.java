package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.FixedTestBeans;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-75 [cart]: the JSON cart API (design-spec §4: {@code /cart}, {@code /cart/items}, {@code
 * /cart/items/{itemId}}) shares the session cart and the same rules, with money as amount plus
 * currency code and the CSRF token in {@code X-CSRF-TOKEN}.
 *
 * <p>Legacy had no API ({@code P/docroot/WEB-INF/web.xml:91-158}); deviation (ADR-0004). Rules and
 * prices as in the HTML tests: re-add resets to 1 ({@code ShoppingCartLocalEJB.java:111-113}),
 * count of distinct items ({@code ShoppingCartLocalEJB.java:96-102}), EST-1 16.50 (:554) and EST-4
 * 18.50 (:629) in {@code P/docroot/populate/Populate-UTF8.xml}; 2 x 16.50 + 18.50 = 51.50.
 */
@Tag("cart")
@Tag("deviation")
class CartApiContractTest extends CartContract {

  CartApiContractTest(MockMvc mvc) {
    super(mvc);
  }

  /**
   * The session's CSRF token, read from a page form ({@link CartContract#csrf}). Sent in {@code
   * X-CSRF-TOKEN}: the token is per session, so the API accepts it (design-spec §9). {@code GET
   * /api/v1/csrf} belongs to the signon slice (FR-75 [csrf]) and is not used here.
   */
  private String apiToken(MockHttpSession session) throws Exception {
    return csrf(session);
  }

  private DocumentContext call(MockHttpServletRequestBuilder request, ResultMatcher expected)
      throws Exception {
    String body =
        mvc.perform(request.accept(MediaType.APPLICATION_JSON))
            .andExpect(expected)
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    return JsonPath.parse(body.isEmpty() ? "{}" : body);
  }

  private DocumentContext send(
      MockHttpSession session,
      MockHttpServletRequestBuilder request,
      String json,
      ResultMatcher expected)
      throws Exception {
    request.session(session).header(Csrf.HEADER, apiToken(session));
    if (json != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(json);
    }
    return call(request, expected);
  }

  private DocumentContext addItem(MockHttpSession session, String itemId) throws Exception {
    return send(
        session, post("/api/v1/cart/items"), "{\"itemId\":\"" + itemId + "\"}", status().isOk());
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] adds items and returns the cart with count and total")
  void addsItemsAndReturnsTheCart() throws Exception {
    MockHttpSession session = new MockHttpSession();
    addItem(session, "EST-1");
    addItem(session, "EST-4");
    send(session, patch("/api/v1/cart/items/{id}", "EST-1"), "{\"quantity\":2}", status().isOk());

    DocumentContext cart = call(get("/api/v1/cart").session(session), status().isOk());

    List<String> ids = cart.read("$.lines[*].itemId");
    assertThat(ids).containsExactly("EST-1", "EST-4");
    assertThat(cart.read("$.count", Integer.class)).isEqualTo(2);
    assertThat(money(cart.read("$.total.amount", String.class), cart.read("$.total.currency")))
        .isEqualTo(money("51.50", "USD"));
    assertThat(
            money(
                cart.read("$.lines[0].unitPrice.amount", String.class),
                cart.read("$.lines[0].unitPrice.currency")))
        .isEqualTo(money("16.50", "USD"));
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] re-adding an item resets its quantity to 1")
  void reAddResets() throws Exception {
    MockHttpSession session = new MockHttpSession();
    addItem(session, "EST-1");
    send(session, patch("/api/v1/cart/items/{id}", "EST-1"), "{\"quantity\":4}", status().isOk());

    DocumentContext cart = addItem(session, "EST-1");

    assertThat(cart.read("$.lines[0].quantity", Integer.class)).isEqualTo(1);
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] a quantity of 0 removes and above 999 is a 400 with fields")
  void quantityRules() throws Exception {
    MockHttpSession session = new MockHttpSession();
    addItem(session, "EST-1");
    addItem(session, "EST-4");

    DocumentContext error =
        send(
            session,
            patch("/api/v1/cart/items/{id}", "EST-1"),
            "{\"quantity\":1000}",
            status().isBadRequest());
    assertThat(error.read("$.status", Integer.class)).isEqualTo(400);
    assertThat(error.read("$.correlationId", String.class))
        .isEqualTo(FixedTestBeans.CORRELATION_ID);
    Map<String, Object> fields = error.read("$.fields");
    assertThat(fields).isNotEmpty();

    DocumentContext cart =
        send(
            session,
            patch("/api/v1/cart/items/{id}", "EST-1"),
            "{\"quantity\":0}",
            status().isOk());
    List<String> ids = cart.read("$.lines[*].itemId");
    assertThat(ids).containsExactly("EST-4");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] DELETE removes a line")
  void deleteRemoves() throws Exception {
    MockHttpSession session = new MockHttpSession();
    addItem(session, "EST-1");
    addItem(session, "EST-4");

    DocumentContext cart =
        send(session, delete("/api/v1/cart/items/{id}", "EST-4"), null, status().isOk());

    List<String> ids = cart.read("$.lines[*].itemId");
    assertThat(ids).containsExactly("EST-1");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] adding an unknown item is a JSON 404 and changes nothing")
  void unknownItemIs404() throws Exception {
    MockHttpSession session = new MockHttpSession();
    addItem(session, "EST-1");

    DocumentContext error =
        send(
            session, post("/api/v1/cart/items"), "{\"itemId\":\"EST-999\"}", status().isNotFound());
    assertThat(error.read("$.status", Integer.class)).isEqualTo(404);

    List<String> ids =
        call(get("/api/v1/cart").session(session), status().isOk()).read("$.lines[*].itemId");
    assertThat(ids).containsExactly("EST-1");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] the API and the HTML pages share one session cart")
  void sharesTheSessionCart() throws Exception {
    MockHttpSession session = new MockHttpSession();
    addItem(session, "EST-4");
    add(session, "EST-1");

    assertThat(cart(session).itemIds()).containsExactly("EST-4", "EST-1");
  }

  private static MockHttpServletRequestBuilder patch(String path, Object... vars) {
    return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
            CONTEXT_PATH + path, vars)
        .contextPath(CONTEXT_PATH);
  }

  private static MockHttpServletRequestBuilder delete(String path, Object... vars) {
    return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
            CONTEXT_PATH + path, vars)
        .contextPath(CONTEXT_PATH);
  }
}
