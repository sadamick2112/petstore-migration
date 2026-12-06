package com.example.petstore.contract.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-20 [cart screen]: every HTML response is UTF-8 (AUD-66). Legacy: {@code
 * EncodingFilter.java:59-78}, {@code template.jsp:39}, {@code TemplateServlet.java:249}. Deviation
 * (ADR-0018: UTF-8 forced on request and response). Each screen is checked in ja_JP and zh_CN: the
 * {@code Content-Type} says UTF-8 and the bytes decode as UTF-8 to the locale's legacy banner text
 * {@code banner.cart_link} ({@code contract/text/<locale>.tsv}: {@code P/docroot/ja/banner.jsp:63},
 * {@code P/docroot/zh/banner.jsp:63}).
 */
@Tag("cart")
@Tag("deviation")
class CartUtf8ContractTest extends CartContract {

  CartUtf8ContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-20][ADR-0018] cart.screen is UTF-8")
  @CsvSource({"ja_JP", "zh_CN"})
  void cartScreenIsUtf8(String locale) throws Exception {
    MockHttpSession session = sessionIn(locale);
    add(session, "EST-1");

    String html =
        Pages.utf8Html(
            mvc.perform(get("/cart.screen").session(session).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse());

    assertThat(html).contains(LegacyText.get(locale, "banner.cart_link"));
  }
}
