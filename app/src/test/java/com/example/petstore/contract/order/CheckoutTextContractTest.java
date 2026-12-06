package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-19 [checkout screens]: {@code enter_order_information}, {@code order_complete} and {@code
 * cart_empty_order_error} show the legacy visible text of the current locale (including partly
 * English ja_JP texts, AUD-62). Expected texts: the rows of {@code contract/text/<locale>.tsv} for
 * each screen, each citing its legacy line ({@code P/docroot/enter_order_information.jsp}, {@code
 * order_completed.jsp}, {@code cart_empty_order_error.jsp}, their {@code ja/} and {@code zh/}
 * copies, {@code screendefinitions_<locale>.xml}). Each locale's demo user signs on, which sets the
 * locale (FR-18; {@code Populate-UTF8.xml:139,168,197}).
 */
@Tag("order")
@Tag("parity")
class CheckoutTextContractTest extends OrderContract {

  CheckoutTextContractTest(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc, outbox);
  }

  private String screenText(String locale, String screen) throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(
        session,
        switch (locale) {
          case "ja_JP" -> "j2ee-ja";
          case "zh_CN" -> "j2ee-zh";
          default -> "j2ee";
        });
    return Pages.text(
        switch (screen) {
          case "enter_order_information" -> {
            add(session, "EST-1", 1);
            yield page(get("/enter_order_information.screen").session(session), status().isOk());
          }
          case "order_complete" -> {
            add(session, "EST-1", 1);
            String html =
                Pages.body(
                    placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());
            // Wait for this order's hand-off, so none is in flight when the next test runs.
            OutboxAwait.document(outbox, orderIdIn(html));
            yield html;
          }
          case "cart_empty_order_error" ->
              Pages.body(
                  placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());
          default -> throw new IllegalArgumentException(screen);
        });
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-19] each checkout screen shows its legacy text")
  @CsvSource({
    "en_US, enter_order_information", "en_US, order_complete", "en_US, cart_empty_order_error",
    "ja_JP, enter_order_information", "ja_JP, order_complete", "ja_JP, cart_empty_order_error",
    "zh_CN, enter_order_information", "zh_CN, order_complete", "zh_CN, cart_empty_order_error"
  })
  void screenShowsLegacyText(String locale, String screen) throws Exception {
    String text = screenText(locale, screen);

    Map<String, String> expected = LegacyText.screen(locale, screen);
    assertThat(expected).isNotEmpty();
    expected.forEach((key, value) -> assertThat(text).as(key).contains(value));
  }
}
