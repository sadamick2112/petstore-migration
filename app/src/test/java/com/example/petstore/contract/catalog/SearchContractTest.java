package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Prices;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-06: search splits on whitespace and returns the current locale's items matching ANY keyword in
 * product name, category ID or item description; {@code %} and {@code _} are wildcards; results
 * show unit cost and are paged; an empty query or no match shows the no-results message.
 *
 * <p>Legacy: {@code GenericCatalogDAO.java:343-366} (StringTokenizer, {@code %kw%} for each of the
 * three columns), {@code CatalogDAOSQL.xml:112-127} (SEARCH_ITEMS, OR of the keywords), {@code
 * P/docroot/search.jsp:63-124}. Expected item sets were derived by applying that SQL to {@code
 * P/docroot/populate/Populate-UTF8.xml}; SEARCH_ITEMS has no ORDER BY, so results are sets.
 */
@Tag("catalog")
@Tag("parity")
class SearchContractTest extends CatalogContract {

  SearchContractTest(MockMvc mvc) {
    super(mvc);
  }

  private static MockHttpServletRequestBuilder search(String keywords) {
    // start/count given explicitly so all matches fit one page (search.jsp:63-72).
    return get("/search.screen")
        .param("keywords", keywords)
        .param("start", "0")
        .param("count", "50");
  }

  @Test
  @DisplayName("[FR-06] matches a keyword in the product name")
  void matchesProductName() throws Exception {
    // Product FI-FW-01 "Koi" (Populate-UTF8.xml:314) has EST-4 (:627) and EST-5 (:650).
    assertThat(itemIds(page(search("koi")))).containsExactlyInAnyOrder("EST-4", "EST-5");
  }

  @Test
  @DisplayName("[FR-06] matches a keyword in the category ID")
  void matchesCategoryId() throws Exception {
    // lower(catid) like '%reptiles%': REPTILES items EST-11 (:788), EST-12 (:811), EST-13 (:834).
    assertThat(itemIds(page(search("reptiles"))))
        .containsExactlyInAnyOrder("EST-11", "EST-12", "EST-13");
  }

  @Test
  @DisplayName("[FR-06] matches a keyword in the item description")
  void matchesItemDescription() throws Exception {
    // Only EST-3's item description contains "australia": "Salt Water fish from Australia"
    // (Populate-UTF8.xml:608); product descriptions are not searched (b.descn is item_details).
    assertThat(itemIds(page(search("australia")))).containsExactly("EST-3");
  }

  @Test
  @DisplayName("[FR-06] returns items matching ANY of several keywords")
  void matchesAnyKeyword() throws Exception {
    // koi -> EST-4, EST-5; tiger -> Tiger Shark FI-SW-02 (:297) item EST-3; zzq matches nothing.
    assertThat(itemIds(page(search("koi tiger zzq"))))
        .containsExactlyInAnyOrder("EST-3", "EST-4", "EST-5");
  }

  @Test
  @DisplayName("[FR-06] treats a user-typed _ as a one-character wildcard")
  void underscoreIsAWildcard() throws Exception {
    // '%t_ger%' matches "tiger shark" only: EST-3.
    assertThat(itemIds(page(search("t_ger")))).containsExactly("EST-3");
  }

  @Test
  @DisplayName("[FR-06] treats a user-typed % as a wildcard")
  void percentIsAWildcard() throws Exception {
    // '%%%' matches every en_US item: EST-1..EST-28 (Populate-UTF8.xml:552-1197).
    assertThat(itemIds(page(search("%")))).hasSize(28).contains("EST-1", "EST-15", "EST-28");
  }

  @Test
  @DisplayName("[FR-06] results show the unit cost")
  void resultsShowUnitCost() throws Exception {
    // search.jsp:111 formats item.unitCost. EST-4/EST-5 unit cost 12.00 (Populate-UTF8.xml:630,
    // :653); their list price 18.50 (:629, :652) is not shown.
    String html = page(search("koi"));

    assertThat(money(Prices.in(html))).containsExactly("12 USD", "12 USD");
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "search.results_heading"));
  }

  @Test
  @DisplayName("[FR-06] results are paged two at a time by default with a Next link")
  void resultsArePaged() throws Exception {
    // search.jsp:63-72 defaults start 0, count 2; 28 matches, so Next has start=2 (Page.java).
    String html = page(get("/search.screen").param("keywords", "%"));

    assertThat(itemIds(html)).hasSize(2);
    assertThat(Pages.links(html, "search.screen"))
        .filteredOn(l -> l.params().containsKey("start"))
        .singleElement()
        .satisfies(l -> {
          assertThat(l.params()).containsEntry("start", "2").containsEntry("keywords", "%");
        });
  }

  @Test
  @DisplayName("[FR-06] an empty query shows the no-results message")
  void emptyQueryShowsNoResults() throws Exception {
    // search.jsp:76-81: keywords == '' -> "No results were found for your search."
    String html = page(get("/search.screen").param("keywords", ""));

    assertThat(itemIds(html)).isEmpty();
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "search.no_results"));
  }

  @Test
  @DisplayName("[FR-06] a query with no match shows the no-results message")
  void noMatchShowsNoResults() throws Exception {
    String html = page(search("zzq"));

    assertThat(itemIds(html)).isEmpty();
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "search.no_results"));
  }

  @Test
  @DisplayName("[FR-06] searches only the current locale's items")
  void searchesTheCurrentLocale() throws Exception {
    // ja_JP: product FI-FW-01 is 鯉 (Populate-UTF8.xml:319); "koi" is not a ja name, 鯉 is.
    assertThat(itemIds(page(search("鯉").session(sessionIn("ja_JP")))))
        .containsExactlyInAnyOrder("EST-4", "EST-5");
    assertThat(itemIds(page(search("koi").session(sessionIn("ja_JP"))))).isEmpty();
  }
}
