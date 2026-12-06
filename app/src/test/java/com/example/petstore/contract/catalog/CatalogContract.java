package com.example.petstore.contract.catalog;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Price;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Browser-like helpers for the {@code catalog} slice tests. */
abstract class CatalogContract extends ContractTestBase {

  CatalogContract(MockMvc mvc) {
    super(mvc);
  }

  /** A session whose locale was set with {@code changelocale.do} (design-spec §2, FR-16). */
  MockHttpSession sessionIn(String locale) throws Exception {
    MockHttpSession session = new MockHttpSession();
    if (!locale.equals("en_US")) {
      mvc.perform(get("/changelocale.do?locale={locale}", locale).session(session))
          .andExpect(status().isFound());
    }
    return session;
  }

  /** The HTML of a 200 response, as UTF-8. */
  String page(MockHttpServletRequestBuilder request) throws Exception {
    return page(request, status().isOk());
  }

  String page(MockHttpServletRequestBuilder request, ResultMatcher expectedStatus)
      throws Exception {
    return Pages.body(
        mvc.perform(request.accept(MediaType.TEXT_HTML)).andExpect(expectedStatus).andReturn());
  }

  /** The distinct {@code item_id}s linked with {@code item.screen}, in document order. */
  static Set<String> itemIds(String html) {
    return linked(html, "item.screen", "item_id");
  }

  /** The distinct {@code product_id}s linked with {@code product.screen}, in document order. */
  static Set<String> productIds(String html) {
    return linked(html, "product.screen", "product_id");
  }

  static Set<String> linked(String html, String path, String param) {
    Set<String> ids = new LinkedHashSet<>();
    Pages.links(html, path).stream()
        .map(link -> link.params().get(param))
        .filter(id -> id != null)
        .forEach(ids::add);
    return ids;
  }

  /** Prices as "amount currency" with the amount compared by value (16.50 == 16.5). */
  static List<String> money(List<Price> prices) {
    return prices.stream().map(p -> money(p.amount(), p.currency())).toList();
  }

  static String money(String amount, String currency) {
    return new BigDecimal(amount).stripTrailingZeros().toPlainString() + " " + currency;
  }
}
