package com.example.petstore.contract.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-73: an unknown {@code *.screen} or {@code *.do} returns the localized 404 page without echoing
 * the requested name.
 *
 * <p>Legacy: {@code TemplateServlet.java:248-252} wrote "Error: Definition for screen &lt;name&gt;
 * not found", echoing the name unescaped (AUD-10). Deviation (ADR-0015): a 404 page in the standard
 * layout of the current locale (design-spec §10, owner decision 2026-12-05). Its own {@code
 * not_found} texts are new (OOS-12) and not asserted; the locale is shown by the legacy banner
 * texts of {@code contract/text/<locale>.tsv}.
 */
@Tag("shared")
@Tag("deviation")
class NotFoundContractTest extends ContractTestBase {

  /** A name that appears nowhere in the app, so finding it in the body means it was echoed. */
  private static final String MARKER = "zq_unknown_marker_7731";

  NotFoundContractTest(MockMvc mvc) {
    super(mvc);
  }

  private String notFoundBody(String locale, String path) throws Exception {
    MockHttpSession session = new MockHttpSession();
    if (!locale.equals("en_US")) {
      // design-spec §2: changelocale.do sets the session locale (302).
      mvc.perform(get("/changelocale.do?locale={locale}", locale).session(session))
          .andExpect(status().isFound());
    }
    MockHttpServletRequestBuilder request = get(path).session(session).accept(MediaType.TEXT_HTML);
    byte[] body =
        mvc.perform(request)
            .andExpect(status().isNotFound())
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    return new String(body, StandardCharsets.UTF_8);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-73][ADR-0015] an unknown screen shows the localized 404 page")
  @CsvSource(
      delimiter = '|',
      value = {
        // contract/text/en_US.tsv banner.cart_link, banner.search_button:
        // P/docroot/banner.jsp:62,58
        "en_US | Cart | Search",
        // contract/text/ja_JP.tsv banner.cart_link, banner.search_button:
        // P/docroot/ja/banner.jsp:63,59
        "ja_JP | カート | 検索",
        // contract/text/zh_CN.tsv banner.cart_link, banner.search_button:
        // P/docroot/zh/banner.jsp:63,59
        "zh_CN | 购物筐 | 检索"
      })
  void unknownScreenShowsTheLocalized404(String locale, String cartLink, String searchButton)
      throws Exception {
    String html = notFoundBody(locale, "/" + MARKER + ".screen");

    assertThat(html).contains(cartLink, searchButton);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-73][ADR-0015] an unknown action shows the localized 404 page")
  @CsvSource(
      delimiter = '|',
      value = {
        // contract/text/en_US.tsv banner.cart_link, banner.search_button:
        // P/docroot/banner.jsp:62,58
        "en_US | Cart | Search",
        // contract/text/ja_JP.tsv banner.cart_link, banner.search_button:
        // P/docroot/ja/banner.jsp:63,59
        "ja_JP | カート | 検索",
        // contract/text/zh_CN.tsv banner.cart_link, banner.search_button:
        // P/docroot/zh/banner.jsp:63,59
        "zh_CN | 购物筐 | 检索"
      })
  void unknownActionShowsTheLocalized404(String locale, String cartLink, String searchButton)
      throws Exception {
    String html = notFoundBody(locale, "/" + MARKER + ".do");

    assertThat(html).contains(cartLink, searchButton);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-73][ADR-0015] the 404 page never echoes the requested name")
  @CsvSource({"/" + MARKER + ".screen", "/" + MARKER + ".do"})
  void neverEchoesTheRequestedName(String path) throws Exception {
    // AUD-10 / TemplateServlet.java:248-252: legacy echoed the name; ADR-0015: never.
    String html = notFoundBody("en_US", path);

    // It is the real 404 page (contract/text/en_US.tsv banner.cart_link: P/docroot/banner.jsp:62),
    // not an empty body, and the name is absent.
    assertThat(html).contains("Cart").doesNotContain(MARKER);
  }
}
