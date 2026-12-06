package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-19 [catalog screens]: main, category, product, item and search show the legacy visible text of
 * the current locale, including the partly English ja_JP texts (AUD-62), together with the layout
 * fragments (banner, sidebar, footer).
 *
 * <p>Expected texts: every row of {@code contract/text/<locale>.tsv} for the screen and the
 * fragments; each row's {@code source} column cites the legacy JSP or screen definition line
 * ({@code P/docroot/WEB-INF/screendefinitions_<locale>.xml}, {@code P/docroot/ja/}, {@code
 * P/docroot/zh/}). {@code banner.sign_out} is shown only when signed on, so it belongs to the
 * signon slice. Each screen is requested in the states that show its conditional texts.
 */
@Tag("catalog")
@Tag("parity")
class CatalogTextContractTest extends CatalogContract {

  CatalogTextContractTest(MockMvc mvc) {
    super(mvc);
  }

  /** Requests that together show every text of a screen. */
  private static List<MockHttpServletRequestBuilder> requests(String screen) {
    return switch (screen) {
      case "main" -> List.of(get("/main.screen"));
      // FISH has 4 products (Populate-UTF8.xml:278-345): start 1 shows Previous and Next.
      case "category" -> List.of(get("/category.screen?category_id=FISH&start=1&count=2"));
      // K9-RT-02 has 4 items in every locale (EST-22..25): start 1 shows Previous and Next.
      case "product" -> List.of(get("/product.screen?product_id=K9-RT-02&start=1&count=2"));
      case "item" -> List.of(get("/item.screen?item_id=EST-1"));
      // '%' matches every item: results with Previous and Next; 'zzq' matches none.
      case "search" ->
          List.of(
              get("/search.screen").param("keywords", "%").param("start", "1").param("count", "2"),
              get("/search.screen").param("keywords", "zzq"));
      default -> throw new IllegalArgumentException(screen);
    };
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-19] each catalog screen shows its legacy text")
  @CsvSource({
    "en_US, main", "en_US, category", "en_US, product", "en_US, item", "en_US, search",
    "ja_JP, main", "ja_JP, category", "ja_JP, product", "ja_JP, item", "ja_JP, search",
    "zh_CN, main", "zh_CN, category", "zh_CN, product", "zh_CN, item", "zh_CN, search"
  })
  void screenShowsLegacyText(String locale, String screen) throws Exception {
    MockHttpSession session = sessionIn(locale);
    StringBuilder text = new StringBuilder();
    for (MockHttpServletRequestBuilder request : requests(screen)) {
      text.append(Pages.text(page(request.session(session)))).append(' ');
    }

    Map<String, String> expected = new LinkedHashMap<>(LegacyText.screen(locale, screen));
    expected.putAll(LegacyText.screen(locale, "banner"));
    expected.remove("banner.sign_out");
    expected.putAll(LegacyText.screen(locale, "sidebar"));
    expected.putAll(LegacyText.screen(locale, "footer"));

    assertThat(expected).isNotEmpty();
    expected.forEach((key, value) -> assertThat(text).as(key).contains(value));
  }
}
