package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-20 [catalog screens]: every HTML response is UTF-8 (AUD-66). Legacy: {@code
 * EncodingFilter.java:59-78}, {@code template.jsp:39}, {@code TemplateServlet.java:249}. Deviation
 * (ADR-0018: UTF-8 forced on request and response). Each screen is checked in ja_JP and zh_CN: the
 * {@code Content-Type} says UTF-8 and the bytes decode as UTF-8 to the locale's legacy banner text
 * {@code banner.cart_link} ({@code contract/text/<locale>.tsv}: {@code P/docroot/ja/banner.jsp:63},
 * {@code P/docroot/zh/banner.jsp:63}).
 */
@Tag("catalog")
@Tag("deviation")
class CatalogUtf8ContractTest extends CatalogContract {

  CatalogUtf8ContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-20][ADR-0018] each catalog screen is UTF-8")
  @CsvSource({
    "ja_JP, /main.screen",
    "ja_JP, /category.screen?category_id=FISH",
    "ja_JP, /product.screen?product_id=FI-SW-01",
    "ja_JP, /item.screen?item_id=EST-1",
    "ja_JP, /search.screen?keywords=koi",
    "zh_CN, /main.screen",
    "zh_CN, /category.screen?category_id=FISH",
    "zh_CN, /product.screen?product_id=FI-SW-01",
    "zh_CN, /item.screen?item_id=EST-1",
    "zh_CN, /search.screen?keywords=koi"
  })
  void catalogScreenIsUtf8(String locale, String path) throws Exception {
    String html =
        Pages.utf8Html(
            mvc.perform(get(path).session(sessionIn(locale)).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse());

    assertThat(html).contains(LegacyText.get(locale, "banner.cart_link"));
  }
}
