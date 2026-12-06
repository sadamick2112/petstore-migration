package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-11: a category, product or item with no row in the current locale (an unknown ID, or EST-15 in
 * ja_JP) is absent from lists and search, and its screen returns the localized 404 page.
 *
 * <p>Legacy: EST-15 has en-US and zh-CN rows only ({@code
 * P/docroot/populate/Populate-UTF8.xml:882-897}); the DAO returned null for a missing row ({@code
 * GenericCatalogDAO.java:174,227,294}). Deviation (ADR-0018 + addendum "unknown catalog IDs"). The
 * 404 page is localized by its layout (design-spec §10): the ja banner text {@code
 * banner.cart_link} of {@code contract/text/ja_JP.tsv} ({@code P/docroot/ja/banner.jsp:63}).
 */
@Tag("catalog")
@Tag("deviation")
class NotInLocaleContractTest extends CatalogContract {

  NotInLocaleContractTest(MockMvc mvc) {
    super(mvc);
  }

  @Test
  @DisplayName("[FR-11][ADR-0018] EST-15 is absent from its product list in ja_JP")
  void absentFromProductList() throws Exception {
    // FL-DSH-01 Manx (Populate-UTF8.xml:482) has EST-14 (:859, ja row :868) and EST-15 (no ja).
    String html =
        page(get("/product.screen?product_id={id}", "FL-DSH-01").session(sessionIn("ja_JP")));

    assertThat(itemIds(html)).containsExactly("EST-14");
  }

  @Test
  @DisplayName("[FR-11][ADR-0018] EST-15 is listed in en_US and zh_CN")
  void presentWhereItHasRows() throws Exception {
    for (String locale : new String[] {"en_US", "zh_CN"}) {
      String html =
          page(get("/product.screen?product_id={id}", "FL-DSH-01").session(sessionIn(locale)));
      assertThat(itemIds(html)).as(locale).containsExactlyInAnyOrder("EST-14", "EST-15");
    }
  }

  @Test
  @DisplayName("[FR-11][ADR-0018] EST-15 is absent from search in ja_JP")
  void absentFromSearch() throws Exception {
    // lower(catid) like '%cats%' in ja: EST-14, EST-16, EST-17 (EST-15 has no ja row).
    String html =
        page(
            get("/search.screen")
                .param("keywords", "cats")
                .param("start", "0")
                .param("count", "50")
                .session(sessionIn("ja_JP")));

    assertThat(itemIds(html)).containsExactlyInAnyOrder("EST-14", "EST-16", "EST-17");
  }

  @Test
  @DisplayName("[FR-11][ADR-0018] the EST-15 item screen is the localized 404 in ja_JP")
  void itemScreenIs404InJa() throws Exception {
    String html =
        page(
            get("/item.screen?item_id={id}", "EST-15").session(sessionIn("ja_JP")),
            status().isNotFound());

    assertThat(Pages.text(html)).contains(LegacyText.get("ja_JP", "banner.cart_link"));
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-11][ADR-0018] an unknown ID returns the localized 404 page")
  @CsvSource({
    "/category.screen?category_id=NOSUCH",
    "/product.screen?product_id=NOSUCH-01",
    "/item.screen?item_id=EST-999"
  })
  void unknownIdIs404(String path) throws Exception {
    String html = page(get(path).session(sessionIn("ja_JP")), status().isNotFound());

    assertThat(Pages.text(html)).contains(LegacyText.get("ja_JP", "banner.cart_link"));
  }
}
