package com.example.petstore.contract.cart;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Price;
import com.example.petstore.contract.support.Prices;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Browser-like steps for the {@code cart} slice: forms are posted with the CSRF token the pages
 * carry (design-spec §2, §9; ADR-0011), and the cart is read from {@code cart.screen}.
 */
abstract class CartContract extends ContractTestBase {

  /** A cart as {@code cart.screen} shows it. */
  record CartPage(
      String html, List<String> itemIds, Map<String, String> quantities, List<Price> prices) {}

  CartContract(MockMvc mvc) {
    super(mvc);
  }

  MockHttpSession sessionIn(String locale) throws Exception {
    MockHttpSession session = new MockHttpSession();
    switchTo(session, locale);
    return session;
  }

  void switchTo(MockHttpSession session, String locale) throws Exception {
    mvc.perform(get("/changelocale.do?locale={locale}", locale).session(session))
        .andExpect(status().isFound());
  }

  String page(MockHttpServletRequestBuilder request, ResultMatcher expected) throws Exception {
    return Pages.body(
        mvc.perform(request.accept(MediaType.TEXT_HTML)).andExpect(expected).andReturn());
  }

  /** The session's CSRF token, read from the item page's add-to-cart form. */
  String csrf(MockHttpSession session) throws Exception {
    return Csrf.tokenIn(page(get("/item.screen?item_id=EST-1").session(session), status().isOk()));
  }

  /** POST {@code cart.do} with the session's token and the given parameters (name, value, ...). */
  ResultActions cartDo(MockHttpSession session, String... params) throws Exception {
    MockHttpServletRequestBuilder request =
        post("/cart.do").session(session).param(Csrf.PARAMETER, csrf(session));
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    return mvc.perform(request.accept(MediaType.TEXT_HTML));
  }

  /** Adds an item; design-spec §2: 302 to cart.screen. */
  void add(MockHttpSession session, String itemId) throws Exception {
    cartDo(session, "action", "purchase", "itemId", itemId).andExpect(status().isFound());
  }

  CartPage cart(MockHttpSession session) throws Exception {
    String html = page(get("/cart.screen").session(session), status().isOk());
    LinkedHashSet<String> ids = new LinkedHashSet<>();
    Pages.links(html, "item.screen").forEach(l -> ids.add(l.params().get("item_id")));
    Map<String, String> quantities = new LinkedHashMap<>();
    Pages.forms(html)
        .forEach(f ->
            f.fields()
                .forEach((name, value) -> {
                  if (name.startsWith("itemQuantity_")) {
                    quantities.put(name.substring("itemQuantity_".length()), value);
                  }
                }));
    return new CartPage(html, List.copyOf(ids), quantities, Prices.in(html));
  }

  static List<String> money(List<Price> prices) {
    return prices.stream().map(p -> money(p.amount(), p.currency())).toList();
  }

  /** "amount currency", compared by value (16.50 == 16.5). */
  static String money(String amount, String currency) {
    return new BigDecimal(amount).stripTrailingZeros().toPlainString() + " " + currency;
  }
}
