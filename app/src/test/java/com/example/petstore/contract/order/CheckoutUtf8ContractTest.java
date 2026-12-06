package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.order.PurchaseOrderOutbox;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-20 [checkout screens]: every HTML response is UTF-8 (AUD-66). Legacy: {@code
 * EncodingFilter.java:59-78}, {@code template.jsp:39}, {@code TemplateServlet.java:249}. Deviation
 * (ADR-0018: UTF-8 forced on request and response). Each screen is checked in ja_JP and zh_CN: the
 * {@code Content-Type} says UTF-8 and the bytes decode as UTF-8 to the locale's legacy banner text
 * {@code banner.cart_link} ({@code contract/text/<locale>.tsv}: {@code P/docroot/ja/banner.jsp:63},
 * {@code P/docroot/zh/banner.jsp:63}).
 */
@Tag("order")
@Tag("deviation")
class CheckoutUtf8ContractTest extends OrderContract {

  CheckoutUtf8ContractTest(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc, outbox);
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-20][ADR-0018] each checkout screen is UTF-8")
  @CsvSource({
    "ja_JP, enter_order_information", "ja_JP, order_complete", "ja_JP, cart_empty_order_error",
    "zh_CN, enter_order_information", "zh_CN, order_complete", "zh_CN, cart_empty_order_error"
  })
  void checkoutScreenIsUtf8(String locale, String screen) throws Exception {
    MockHttpSession session = sessionIn("en_US");
    // Populate-UTF8.xml:168 j2ee-ja ja_JP, :197 j2ee-zh zh_CN (sign-on sets the locale, FR-18).
    signOn(session, locale.equals("ja_JP") ? "j2ee-ja" : "j2ee-zh");
    if (!screen.equals("cart_empty_order_error")) {
      add(session, "EST-1", 1);
    }
    MockHttpServletResponse response =
        screen.equals("enter_order_information")
            ? mvc.perform(
                    get("/enter_order_information.screen")
                        .session(session)
                        .accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
            : placeOrder(session, checkoutForm())
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();

    String html = Pages.utf8Html(response);
    if (screen.equals("order_complete")) {
      // Wait for this order's hand-off, so none is in flight when the next test runs.
      OutboxAwait.document(outbox, orderIdIn(html));
    }
    assertThat(html).contains(LegacyText.get(locale, "banner.cart_link"));
  }
}
