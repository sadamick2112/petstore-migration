package com.example.petstore.contract.signon;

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
 * FR-20 [sign-on screens]: every HTML response is UTF-8 (AUD-66). Legacy: {@code
 * EncodingFilter.java:59-78}, {@code template.jsp:39}, {@code TemplateServlet.java:249}. Deviation
 * (ADR-0018: UTF-8 forced on request and response). Each screen is checked in ja_JP and zh_CN: the
 * {@code Content-Type} says UTF-8 and the bytes decode as UTF-8 to the locale's legacy banner text
 * {@code banner.cart_link} ({@code contract/text/<locale>.tsv}: {@code P/docroot/ja/banner.jsp:63},
 * {@code P/docroot/zh/banner.jsp:63}).
 */
@Tag("signon")
@Tag("deviation")
class SignonUtf8ContractTest extends SignonContract {

  SignonUtf8ContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-20][ADR-0018] each sign-on screen is UTF-8")
  @CsvSource({
    "ja_JP, /signon.screen", "ja_JP, /signon_error.screen", "ja_JP, /signon_welcome.screen",
    "zh_CN, /signon.screen", "zh_CN, /signon_error.screen", "zh_CN, /signon_welcome.screen"
  })
  void signonScreenIsUtf8(String locale, String path) throws Exception {
    MockHttpSession session = sessionIn(locale);
    if (path.equals("/signon_welcome.screen")) {
      signOn(session, demoUser(locale), DEMO_PASSWORD, false);
    }

    String html =
        Pages.utf8Html(
            mvc.perform(get(path).session(session).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse());

    assertThat(html).contains(LegacyText.get(locale, "banner.cart_link"));
  }
}
