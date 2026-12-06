package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-70: there is no {@code /Populate} endpoint (404); in dev and test the app starts with the seed
 * data, with no setup request.
 *
 * <p>Legacy: {@code P/docroot/WEB-INF/web.xml:120-138,155-158} mapped {@code PopulateServlet}
 * ({@code PopulateServlet.java:104-177}), reached from {@code P/docroot/index.jsp:77-80} and {@code
 * P/docroot/populating.jsp:47}; the first visitor seeded the database (AUD-7–9, AUD-60). Deviation
 * (ADR-0005): Flyway seeds at startup.
 */
@Tag("catalog")
@Tag("deviation")
class NoPopulateContractTest extends CatalogContract {

  NoPopulateContractTest(MockMvc mvc) {
    super(mvc);
  }

  @Test
  @DisplayName("[FR-70][ADR-0005] /Populate returns 404")
  void populateIs404() throws Exception {
    // The app's localized 404 page (design-spec §10), not a bare container 404: en banner text
    // banner.cart_link (contract/text/en_US.tsv, P/docroot/banner.jsp:62).
    String cart = LegacyText.get("en_US", "banner.cart_link");
    assertThat(Pages.text(page(get("/Populate"), status().isNotFound()))).contains(cart);
    assertThat(
            Pages.text(page(get("/Populate").param("forcefully", "true"), status().isNotFound())))
        .contains(cart);
  }

  @Test
  @DisplayName("[FR-70][ADR-0005] the seed data is there on the first request")
  void seedIsLoadedAtStartup() throws Exception {
    // The first request after the reset, with no setup call: FISH lists its 4 seed products
    // (Populate-UTF8.xml:278-345) by name.
    String html = page(get("/category.screen?category_id=FISH&start=0&count=50"));

    assertThat(productIds(html)).containsExactly("FI-SW-01", "FI-FW-02", "FI-FW-01", "FI-SW-02");
  }
}
