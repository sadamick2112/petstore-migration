package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.BaseMessages;
import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Price;
import com.example.petstore.contract.support.Prices;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.w3c.dom.Document;

/**
 * Checkout fixes: FR-25 [order.do] (ADR-0010), FR-56 [empty checkout] (ADR-0020), FR-57 [order and
 * XML total] (ADR-0017), FR-62 (ADR-0016), FR-65 and FR-67 (ADR-0007), FR-68 (ADR-0008).
 *
 * <p>Legacy: {@code signon-config.xml:50-79} (order.do unprotected, AUD-5), {@code
 * OrderHTMLAction.java:82-158}, {@code OrderEJBAction.java:118-146} (float total, {@code new
 * Date()}), {@code XMLDocumentUtils.java:305-311} ({@code Float.toString}), {@code
 * CreditCard.java:68-73,108-112}. Prices: {@code Populate-UTF8.xml} EST-1 en 16.50 (:554), ja 1951
 * (:562); EST-4 en 18.50 (:629), ja 1323 (:636); EST-15 has no ja row (:882-897). The fixed test
 * clock is 2026-01-15T10:00:00Z in UTC (design-spec §13).
 */
@Tag("order")
@Tag("deviation")
class CheckoutRulesContractTest extends OrderContract {

  private static final Duration QUIET = Duration.ofMillis(300);

  CheckoutRulesContractTest(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc, outbox);
  }

  @Test
  @DisplayName("[FR-25][ADR-0010] order.do needs sign-on and places nothing anonymously")
  void orderDoNeedsSignOn() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1", 1);
    int before = handedOff();

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request =
        post("/order.do").session(session).param(Csrf.PARAMETER, csrf(session));
    checkoutForm().forEach(request::param);
    mvc.perform(request).andExpect(forwardedUrl("/signon.screen"));

    OutboxAwait.staysAt(outbox, before, QUIET);
  }

  @Test
  @DisplayName("[FR-56][ADR-0020] with no purchasable line left, checkout is an empty cart")
  void onlyUnpurchasableLinesIsEmpty() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-15", 1);
    signOn(session, "j2ee-ja"); // preferred language ja_JP (Populate-UTF8.xml:168)
    int before = handedOff();

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    assertThat(Pages.text(html))
        .contains(LegacyText.get("ja_JP", "cart_empty_order_error.message"));
    OutboxAwait.staysAt(outbox, before, QUIET);
  }

  @Test
  @DisplayName("[FR-56][ADR-0020] an unpurchasable line is left out of the order")
  void unpurchasableLineIsLeftOut() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-15", 1);
    add(session, "EST-1", 1);
    signOn(session, "j2ee-ja");

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    Document po = orderDocument(html);
    assertThat(count(po, "/PurchaseOrder/LineItem")).isEqualTo(1);
    assertThat(text(po, "/PurchaseOrder/LineItem/ItemId")).isEqualTo("EST-1");
    assertThat(text(po, "/PurchaseOrder/TotalPrice")).isEqualTo("1951");
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-57][ADR-0017] the cart total and the XML TotalPrice are the same amount")
  @CsvSource({"j2ee, 51.50, USD", "j2ee-ja, 5225, JPY"})
  void cartAndXmlTotalsAgree(String user, String total, String currency) throws Exception {
    // en: 2 x 16.50 + 18.50 = 51.50; ja: 2 x 1951 + 1323 = 5225 (currency scale, §7).
    MockHttpSession session = sessionIn("en_US");
    signOn(session, user);
    add(session, "EST-1", 2);
    add(session, "EST-4", 1);
    List<Price> cart = Prices.in(page(get("/cart.screen").session(session), status().isOk()));
    assertThat(cart).last().isEqualTo(new Price(total, currency));

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    assertThat(text(orderDocument(html), "/PurchaseOrder/TotalPrice")).isEqualTo(total);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-62][ADR-0016] a missing required field re-renders the form and orders nothing")
  @CsvSource({
    "family_name_a, contact.familyName.required",
    "given_name_a, contact.givenName.required",
    "address_1_a, contact.street1.required",
    "city_a, contact.city.required",
    "state_or_province_a, contact.state.required",
    "postal_code_a, contact.zip.required",
    "telephone_number_a, contact.phone.required",
    "family_name_b, contact.familyName.required",
    "given_name_b, contact.givenName.required",
    "address_1_b, contact.street1.required",
    "city_b, contact.city.required",
    "state_or_province_b, contact.state.required",
    "postal_code_b, contact.zip.required",
    "telephone_number_b, contact.phone.required"
  })
  void missingRequiredField(String field, String errorKey) throws Exception {
    // OrderHTMLAction.java:88-158 required fields (AUD-40).
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);
    Map<String, String> form = new LinkedHashMap<>(checkoutForm());
    form.put(field, "");
    int before = handedOff();

    String html = Pages.body(placeOrder(session, form).andExpect(status().isOk()).andReturn());

    Map<String, String> kept =
        Pages.forms(html).stream()
            .filter(f -> f.action().endsWith("/order.do"))
            .findFirst()
            .orElseThrow()
            .fields();
    String other = field.startsWith("city") ? "postal_code_b" : "city_b";
    assertThat(kept).containsEntry(other, checkoutForm().get(other));
    // ADR-0016 addendum: the field error is the English base text in en_US.
    assertThat(Pages.text(html)).contains(BaseMessages.get(errorKey));
    OutboxAwait.staysAt(outbox, before, QUIET);
  }

  @Test
  @DisplayName("[FR-62][ADR-0016] email and country are optional")
  void emailAndCountryOptional() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);
    Map<String, String> form = new LinkedHashMap<>(checkoutForm());
    form.put("email_b", "");
    form.put("country_b", "");

    String html = Pages.body(placeOrder(session, form).andExpect(status().isOk()).andReturn());

    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "order_complete.heading"));
    assertThat(text(orderDocument(html), "/PurchaseOrder/ShippingInfo/ContactInfo/Email"))
        .isEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-65][ADR-0007] prices are plain decimals at the currency scale")
  @CsvSource({"j2ee, 16.50", "j2ee-ja, 1951"})
  void plainDecimals(String user, String price) throws Exception {
    // Legacy Float.toString would write 16.5 and 1951.0 (XMLDocumentUtils.java:305-311).
    MockHttpSession session = sessionIn("en_US");
    signOn(session, user);
    add(session, "EST-1", 1);

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    Document po = orderDocument(html);
    assertThat(text(po, "/PurchaseOrder/LineItem/UnitPrice")).isEqualTo(price);
    assertThat(text(po, "/PurchaseOrder/TotalPrice")).isEqualTo(price);
  }

  @Test
  @DisplayName("[FR-67][ADR-0007] OrderDate is today from the injected clock, yyyy-MM-dd")
  void orderDateFromTheClock() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    // FixedTestBeans: 2026-01-15T10:00:00Z, petstore.time-zone UTC.
    assertThat(text(orderDocument(html), "/PurchaseOrder/OrderDate")).isEqualTo("2026-01-15");
  }

  @Test
  @DisplayName("[FR-68][ADR-0008] every order carries the masked dummy card, never the customer's")
  void dummyCard() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee"); // own card: Meow Card 123456789 (Populate-UTF8.xml:133-135)
    add(session, "EST-1", 1);

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    String xml = OutboxAwait.document(outbox, orderIdIn(html)).xml();
    Document po = validPurchaseOrder(xml);
    // ADR-0008: 1234-2334 masked, Duke Express, 10/2001 (OrderHTMLAction.java:82).
    assertThat(text(po, "/PurchaseOrder/CreditCard/CardNumber")).isEqualTo("****2334");
    assertThat(text(po, "/PurchaseOrder/CreditCard/CardType")).isEqualTo("Duke Express");
    assertThat(text(po, "/PurchaseOrder/CreditCard/ExpiryDate")).isEqualTo("10/2001");
    assertThat(xml).doesNotContain("123456789", "Meow Card", "1234-2334");
  }
}
