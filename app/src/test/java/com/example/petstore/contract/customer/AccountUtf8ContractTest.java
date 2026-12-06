package com.example.petstore.contract.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-20 [account screens]: every HTML response is UTF-8 (AUD-66). Legacy: {@code
 * EncodingFilter.java:59-78}, {@code template.jsp:39}, {@code TemplateServlet.java:249}. Deviation
 * (ADR-0018: UTF-8 forced on request and response). Each screen is checked in ja_JP and zh_CN: the
 * {@code Content-Type} says UTF-8 and the bytes decode as UTF-8 to the locale's legacy banner text
 * {@code banner.cart_link} ({@code contract/text/<locale>.tsv}: {@code P/docroot/ja/banner.jsp:63},
 * {@code P/docroot/zh/banner.jsp:63}).
 */
@Tag("customer")
@Tag("deviation")
class AccountUtf8ContractTest extends CustomerContract {

  AccountUtf8ContractTest(MockMvc mvc) {
    super(mvc);
  }

  private static String demoUser(String locale) {
    // Populate-UTF8.xml:168 j2ee-ja ja_JP, :197 j2ee-zh zh_CN (sign-on sets the locale, FR-18).
    return locale.equals("ja_JP") ? "j2ee-ja" : "j2ee-zh";
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-20][ADR-0018] each account screen is UTF-8")
  @CsvSource({
    "ja_JP, customer", "ja_JP, update_customer", "ja_JP, create_customer",
    "zh_CN, customer", "zh_CN, update_customer", "zh_CN, create_customer"
  })
  void accountScreenIsUtf8(String locale, String screen) throws Exception {
    MockHttpSession session = sessionIn(locale);
    MockHttpServletResponse response;
    if (screen.equals("create_customer")) {
      response =
          createUser(session, "utf8-" + locale, NEW_PASSWORD, NEW_PASSWORD)
              .andExpect(status().isOk())
              .andReturn()
              .getResponse();
    } else {
      signOn(session, demoUser(locale), DEMO_PASSWORD);
      response =
          mvc.perform(get("/" + screen + ".screen").session(session).accept(MediaType.TEXT_HTML))
              .andExpect(status().isOk())
              .andReturn()
              .getResponse();
    }

    assertThat(Pages.utf8Html(response)).contains(LegacyText.get(locale, "banner.cart_link"));
  }
}
