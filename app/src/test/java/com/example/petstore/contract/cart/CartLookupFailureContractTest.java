package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.contract.support.FixedTestBeans;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-74: if a cart line's catalog lookup fails, the user sees the error page; the line is not
 * silently dropped.
 *
 * <p>Legacy: {@code ShoppingCartLocalEJB.java:104-106} caught the lookup failure and skipped the
 * line (AUD-54). Deviation (ADR-0015). Failure seam (design-spec §13): {@code CatalogService.item}
 * throws during {@code cart.screen}. Error texts: {@code contract/text/en_US.tsv} {@code
 * general_error.heading} ({@code P/docroot/general_error.jsp:62}).
 */
@Tag("cart")
@Tag("deviation")
@MockitoSpyBean(types = CatalogService.class)
class CartLookupFailureContractTest extends CartContract {

  private final CatalogService catalog;

  CartLookupFailureContractTest(MockMvc mvc, CatalogService catalog) {
    super(mvc);
    this.catalog = catalog;
  }

  @Test
  @DisplayName("[FR-74][ADR-0015] a failed line lookup shows the error page, not a shorter cart")
  void failedLookupShowsTheErrorPage() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1");
    add(session, "EST-4");

    doThrow(new IllegalStateException("lookup failed")).when(catalog).item(any(), any());
    String html = page(get("/cart.screen").session(session), status().isInternalServerError());

    assertThat(Pages.text(html))
        .contains(LegacyText.get("en_US", "general_error.heading"))
        .contains(FixedTestBeans.CORRELATION_ID);
    assertThat(Pages.links(html, "item.screen")).isEmpty();

    reset(catalog);
    assertThat(cart(session).itemIds()).containsExactly("EST-1", "EST-4");
  }
}
