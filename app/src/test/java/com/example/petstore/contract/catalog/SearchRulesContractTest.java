package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Search and paging rules changed by ADR-0019: case-insensitive keywords (FR-07), only the first 10
 * keywords (FR-08), and the paging fallback and cap (FR-09).
 *
 * <p>Legacy: {@code GenericCatalogDAO.java:343-366} lower-cased the columns but not the keywords,
 * so an upper-case keyword never matched, and used every keyword (AUD-44); {@code
 * P/docroot/category.jsp:66-72} and {@code CatalogHelper.java:97-147} passed {@code start}/{@code
 * count} through unchecked (AUD-61). Expected items come from {@code
 * P/docroot/populate/Populate-UTF8.xml} (lines cited).
 */
@Tag("catalog")
@Tag("deviation")
class SearchRulesContractTest extends CatalogContract {

  SearchRulesContractTest(MockMvc mvc) {
    super(mvc);
  }

  private static MockHttpServletRequestBuilder search(String keywords) {
    return get("/search.screen")
        .param("keywords", keywords)
        .param("start", "0")
        .param("count", "50");
  }

  private static MockHttpServletRequestBuilder fish(String start, String count) {
    MockHttpServletRequestBuilder request = get("/category.screen").param("category_id", "FISH");
    if (start != null) {
      request.param("start", start);
    }
    if (count != null) {
      request.param("count", count);
    }
    return request;
  }

  @Test
  @DisplayName("[FR-07][ADR-0019] an upper-case keyword matches")
  void upperCaseKeywordMatches() throws Exception {
    // Koi (Populate-UTF8.xml:314): EST-4, EST-5.
    assertThat(itemIds(page(search("KOI")))).containsExactlyInAnyOrder("EST-4", "EST-5");
  }

  @Test
  @DisplayName("[FR-07][ADR-0019] a mixed-case keyword matches")
  void mixedCaseKeywordMatches() throws Exception {
    // Tiger Shark (Populate-UTF8.xml:297): EST-3. "TIGER" lower-cased with Locale.ROOT is "tiger"
    // whatever the machine locale (no dotless i).
    assertThat(itemIds(page(search("TiGeR")))).containsExactly("EST-3");
    assertThat(itemIds(page(search("TIGER")))).containsExactly("EST-3");
  }

  @Test
  @DisplayName("[FR-08][ADR-0019] the 11th keyword is ignored")
  void eleventhKeywordIsIgnored() throws Exception {
    // qz0..qz9 match nothing in the seed; koi would match EST-4/EST-5 but is the 11th keyword.
    String html = page(search("qz0 qz1 qz2 qz3 qz4 qz5 qz6 qz7 qz8 qz9 koi"));

    assertThat(itemIds(html)).isEmpty();
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "search.no_results"));
  }

  @Test
  @DisplayName("[FR-08][ADR-0019] the 10th keyword is used")
  void tenthKeywordIsUsed() throws Exception {
    assertThat(itemIds(page(search("qz0 qz1 qz2 qz3 qz4 qz5 qz6 qz7 qz8 koi"))))
        .containsExactlyInAnyOrder("EST-4", "EST-5");
  }

  @Test
  @DisplayName("[FR-09][ADR-0019] a non-numeric count falls back to 2")
  void nonNumericCountFallsBack() throws Exception {
    // FISH by name: Angelfish FI-SW-01 (:280), Goldfish FI-FW-02 (:331), Koi, Tiger Shark.
    assertThat(productIds(page(fish("0", "abc")))).containsExactly("FI-SW-01", "FI-FW-02");
  }

  @Test
  @DisplayName("[FR-09][ADR-0019] a negative count falls back to 2")
  void negativeCountFallsBack() throws Exception {
    assertThat(productIds(page(fish("0", "-3")))).containsExactly("FI-SW-01", "FI-FW-02");
  }

  @Test
  @DisplayName("[FR-09][ADR-0019] a negative start falls back to 0")
  void negativeStartFallsBack() throws Exception {
    assertThat(productIds(page(fish("-1", "2")))).containsExactly("FI-SW-01", "FI-FW-02");
  }

  @Test
  @DisplayName("[FR-09][ADR-0019] a non-numeric start falls back to 0")
  void nonNumericStartFallsBack() throws Exception {
    assertThat(productIds(page(fish("x", "2")))).containsExactly("FI-SW-01", "FI-FW-02");
  }

  @Test
  @DisplayName("[FR-09][ADR-0019] a count above 50 still pages normally")
  void countAboveTheCapIsServed() throws Exception {
    // The cap itself cannot be observed with the seed: the longest list has 28 rows (< 50).
    assertThat(productIds(page(fish("0", "1000"))))
        .containsExactly("FI-SW-01", "FI-FW-02", "FI-FW-01", "FI-SW-02");
  }
}
