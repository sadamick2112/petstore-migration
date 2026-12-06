package com.example.petstore.contract.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-20: every HTML response, error pages included, is UTF-8.
 *
 * <p>Legacy: {@code EncodingFilter.java:59-78} set UTF-8 on requests and {@code template.jsp:39} on
 * pages, but the {@code TemplateServlet.java:249} error path used {@code 8859_1} (AUD-66).
 * Deviation (ADR-0018: "UTF-8 is forced on both request and response, including error pages"). The
 * {@code shared} slice serves only the error page as HTML, so this checks the 404 page in every
 * locale; the slices' own screens are checked by their FR-20 classes (*Utf8ContractTest;
 * design-spec §13 map, contract review Q4).
 */
@Tag("shared")
@Tag("deviation")
class Utf8ResponseContractTest extends ContractTestBase {

  Utf8ResponseContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-20][ADR-0018] the 404 error page is UTF-8 in every locale")
  @CsvSource(
      delimiter = '|',
      value = {
        // contract/text/en_US.tsv banner.cart_link: P/docroot/banner.jsp:62
        "en_US | Cart",
        // contract/text/ja_JP.tsv banner.cart_link: P/docroot/ja/banner.jsp:63
        "ja_JP | カート",
        // contract/text/zh_CN.tsv banner.cart_link: P/docroot/zh/banner.jsp:63
        "zh_CN | 购物筐"
      })
  void notFoundPageIsUtf8(String locale, String cartLink) throws Exception {
    MockHttpSession session = new MockHttpSession();
    mvc.perform(get("/changelocale.do?locale={locale}", locale).session(session))
        .andExpect(status().isFound());

    MockHttpServletResponse response =
        mvc.perform(get("/no_such_page.screen").session(session).accept(MediaType.TEXT_HTML))
            .andExpect(status().isNotFound())
            .andReturn()
            .getResponse();

    MediaType contentType = MediaType.parseMediaType(response.getHeader(HttpHeaders.CONTENT_TYPE));
    assertThat(contentType.equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(contentType.getCharset()).isEqualTo(StandardCharsets.UTF_8);
    // The bytes themselves are UTF-8: decoding them as UTF-8 yields the locale's legacy text.
    assertThat(new String(response.getContentAsByteArray(), StandardCharsets.UTF_8))
        .contains(cartLink);
  }
}
