package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.order.PurchaseOrderOutbox;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-61: checking out an empty cart shows {@code cart_empty_order_error.screen} and consumes no
 * order ID.
 *
 * <p>Legacy: {@code OrderEJBAction.java:110,130-132} allocated the ID before finding the cart empty
 * (AUD-33); {@code P/docroot/WEB-INF/mappings.xml:108}. Deviation (ADR-0006: empty-cart check
 * first). Texts: {@code contract/text/en_US.tsv} {@code cart_empty_order_error.*}. One test method,
 * so the first real order after the class reset must be 10011 ({@code CounterEJB.java:58-71}).
 */
@Tag("order")
@Tag("deviation")
class EmptyCartOrderContractTest extends OrderContract {

  EmptyCartOrderContractTest(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc, outbox);
  }

  @Test
  @DisplayName("[FR-61][ADR-0006] an empty-cart checkout shows the error and uses no order ID")
  void emptyCartUsesNoOrderId() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");

    String error =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());
    assertThat(Pages.text(error))
        .contains(LegacyText.get("en_US", "cart_empty_order_error.heading"))
        .contains(LegacyText.get("en_US", "cart_empty_order_error.message"));

    add(session, "EST-1", 1);
    String done =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());
    assertThat(orderIdIn(done)).isEqualTo("10011");
  }
}
