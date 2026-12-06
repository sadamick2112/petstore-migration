package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Pages.Form;
import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.w3c.dom.Document;

/**
 * Checkout kept from legacy: FR-24 [enter_order_information.screen], FR-58, FR-59, FR-63.
 *
 * <p>Legacy: {@code P/docroot/WEB-INF/signon-config.xml:50-79}, {@code
 * P/docroot/enter_order_information.jsp:48-326}, {@code OrderEJBAction.java:90-168}, {@code
 * P/docroot/order_completed.jsp:45-55}, {@code PurchaseOrder.java:60-61,256-276}, {@code
 * PurchaseOrder.dtd:38-68}. Seed: {@code P/docroot/populate/Populate-UTF8.xml} (j2ee :116-142;
 * EST-1 FISH/FI-SW-01 list 16.50 :552-554; EST-4 FISH/FI-FW-01 list 18.50 :627-629). Order IDs are
 * not asserted here (FR-60 has its own class: test methods run in random order).
 */
@Tag("order")
@Tag("parity")
class CheckoutContractTest extends OrderContract {

  CheckoutContractTest(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc, outbox);
  }

  @Test
  @DisplayName("[FR-24] an anonymous checkout page shows the sign-on form, then returns to it")
  void checkoutNeedsSignOn() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    mvc.perform(get("/enter_order_information.screen").session(session))
        .andExpect(status().isOk())
        .andExpect(forwardedUrl("/signon.screen"));

    MvcResult result =
        mvc.perform(
                post("/j_signon_check")
                    .session(session)
                    .param("j_username", "j2ee")
                    .param("j_password", DEMO_PASSWORD)
                    .param(Csrf.PARAMETER, csrf(session)))
            .andExpect(status().isFound())
            .andReturn();

    assertThat(java.net.URI.create(result.getResponse().getHeader("Location")).getPath())
        .isEqualTo("/petstore/enter_order_information.screen");
  }

  @Test
  @DisplayName("[FR-58] the checkout form is pre-filled from the account and has no card fields")
  void checkoutFormPrefilled() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);

    String html = page(get("/enter_order_information.screen").session(session), status().isOk());
    Form form =
        Pages.forms(html).stream()
            .filter(f -> f.action().endsWith("/order.do"))
            .findFirst()
            .orElseThrow();

    // enter_order_information.jsp:57-320 pre-fill both blocks from the account (:119-130).
    for (String s : new String[] {"_a", "_b"}) {
      assertThat(form.fields())
          .containsEntry("given_name" + s, "XYZ")
          .containsEntry("family_name" + s, "ABC")
          .containsEntry("address_1" + s, "1234 Anywhere Street")
          .containsEntry("address_2" + s, "Unit 555")
          .containsEntry("city" + s, "Palo Alto")
          .containsEntry("postal_code" + s, "94303")
          .containsEntry("telephone_number" + s, "555-555-5555")
          .containsEntry("email" + s, "aaa@bbb.ccc");
    }
    assertThat(form.method()).isEqualTo("post");
    assertThat(form.fields().keySet()).noneMatch(k -> k.startsWith("credit_card"));
    // :127,:269 states; :150,:292 countries, shipping without China (values: design-spec §8).
    assertThat(Pages.options(html, "state_or_province_a"))
        .containsExactly("California", "New York", "Texas");
    assertThat(Pages.options(html, "state_or_province_b"))
        .containsExactly("California", "New York", "Texas");
    assertThat(Pages.options(html, "country_a")).containsExactly("USA", "Canada", "Japan", "China");
    assertThat(Pages.options(html, "country_b")).containsExactly("USA", "Canada", "Japan");
  }

  @Test
  @DisplayName("[FR-59] a valid order shows Your Order is Complete with ID and email, cart emptied")
  void orderComplete() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    // order_completed.jsp:45-55 (contract/text/en_US.tsv order_complete.*).
    assertThat(Pages.text(html))
        .contains(LegacyText.get("en_US", "order_complete.heading"))
        .contains(LegacyText.get("en_US", "order_complete.order_id_before"))
        .contains("aaa@bbb.ccc");
    List<PlacedOrderDocument> docs = OutboxAwait.documents(outbox, 1);
    assertThat(orderIdIn(html)).isEqualTo(docs.get(0).orderId());
    assertThat(Pages.text(page(get("/cart.screen").session(session), status().isOk())))
        .contains(LegacyText.get("en_US", "cart.empty"));
  }

  @Test
  @DisplayName("[FR-59] no stock check is made")
  void noStockCheck() throws Exception {
    // PopulateSQL.xml:146-161 seeds inventory, but OrderEJBAction never checks it (AUD-36).
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 999);

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "order_complete.heading"));
  }

  @Test
  @DisplayName("[FR-63] checkout hands off one valid PurchaseOrder 1.1 with the expected values")
  void handsOffOnePurchaseOrder() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    add(session, "EST-1", 2);
    add(session, "EST-4", 1);
    signOn(session, "j2ee");

    String html =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    List<PlacedOrderDocument> docs = OutboxAwait.documents(outbox, 1);
    assertThat(docs).hasSize(1);
    PlacedOrderDocument placed = docs.get(0);
    Document po = validPurchaseOrder(placed.xml());

    assertThat(po.getDoctype().getPublicId()).isEqualTo(PO_PUBLIC_ID);
    assertThat(text(po, "/PurchaseOrder/@locale")).isEqualTo("en_US");
    assertThat(text(po, "/PurchaseOrder/OrderId"))
        .isEqualTo(placed.orderId())
        .isEqualTo(orderIdIn(html));
    assertThat(text(po, "/PurchaseOrder/UserId")).isEqualTo("j2ee");
    assertThat(text(po, "/PurchaseOrder/EmailId")).isEqualTo("aaa@bbb.ccc");
    // BillingInfo <- _a.
    String b = "/PurchaseOrder/BillingInfo/ContactInfo/";
    assertThat(text(po, b + "FamilyName")).isEqualTo("ABC");
    assertThat(text(po, b + "GivenName")).isEqualTo("XYZ");
    assertThat(text(po, b + "Address/StreetName[1]")).isEqualTo("1234 Anywhere Street");
    assertThat(text(po, b + "Address/StreetName[2]")).isEqualTo("Unit 555");
    assertThat(text(po, b + "Address/City")).isEqualTo("Palo Alto");
    assertThat(text(po, b + "Address/State")).isEqualTo("California");
    assertThat(text(po, b + "Address/ZipCode")).isEqualTo("94303");
    assertThat(text(po, b + "Address/Country")).isEqualTo("USA");
    assertThat(text(po, b + "Email")).isEqualTo("aaa@bbb.ccc");
    assertThat(text(po, b + "Phone")).isEqualTo("555-555-5555");
    // ShippingInfo <- _b; an empty street 2 writes no second StreetName (design-spec §5).
    String s = "/PurchaseOrder/ShippingInfo/ContactInfo/";
    assertThat(text(po, s + "FamilyName")).isEqualTo("Shipfamily");
    assertThat(text(po, s + "GivenName")).isEqualTo("Bob");
    assertThat(count(po, s + "Address/StreetName")).isEqualTo(1);
    assertThat(text(po, s + "Address/StreetName")).isEqualTo("9 Ship Road");
    assertThat(text(po, s + "Address/City")).isEqualTo("Shipcity");
    assertThat(text(po, s + "Address/State")).isEqualTo("Texas");
    assertThat(text(po, s + "Address/ZipCode")).isEqualTo("75001");
    assertThat(text(po, s + "Address/Country")).isEqualTo("Canada");
    assertThat(text(po, s + "Email")).isEqualTo("ship@example.com");
    assertThat(text(po, s + "Phone")).isEqualTo("555-111-2222");
    // One LineItem per line in cart order (OrderEJBAction.java:133-145); UnitPrice = list price.
    assertThat(count(po, "/PurchaseOrder/LineItem")).isEqualTo(2);
    assertLine(po, 1, "FISH", "FI-SW-01", "EST-1", "0", "2", "16.50");
    assertLine(po, 2, "FISH", "FI-FW-01", "EST-4", "1", "1", "18.50");
    // 2 x 16.50 + 18.50 = 51.50.
    assertThat(text(po, "/PurchaseOrder/TotalPrice")).isEqualTo("51.50");
  }

  private static void assertLine(
      Document po,
      int n,
      String category,
      String product,
      String item,
      String lineNum,
      String quantity,
      String unitPrice)
      throws Exception {
    String l = "/PurchaseOrder/LineItem[" + n + "]/";
    assertThat(text(po, l + "CategoryId")).isEqualTo(category);
    assertThat(text(po, l + "ProductId")).isEqualTo(product);
    assertThat(text(po, l + "ItemId")).isEqualTo(item);
    assertThat(text(po, l + "LineNum")).isEqualTo(lineNum);
    assertThat(text(po, l + "Quantity")).isEqualTo(quantity);
    assertThat(text(po, l + "UnitPrice")).isEqualTo(unitPrice);
  }
}
