package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.order.PurchaseOrderOutbox;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-60: order IDs are {@code "1001"} + a counter, unpadded: the first order after a fresh start is
 * {@code 10011}, the next {@code 10012}.
 *
 * <p>Legacy: {@code CounterEJB.java:58-71} (counter from 1), {@code OrderEJBAction.java:110}
 * (prefix "1001"). The class reset gives a fresh database, and this class has one test method, so
 * its first order is the first after a fresh start.
 */
@Tag("order")
@Tag("parity")
class OrderIdContractTest extends OrderContract {

  OrderIdContractTest(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc, outbox);
  }

  @Test
  @DisplayName("[FR-60] the first two orders are 10011 and 10012")
  void firstTwoOrderIds() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");

    add(session, "EST-1", 1);
    String first =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());
    add(session, "EST-4", 1);
    String second =
        Pages.body(placeOrder(session, checkoutForm()).andExpect(status().isOk()).andReturn());

    assertThat(orderIdIn(first)).isEqualTo("10011");
    assertThat(orderIdIn(second)).isEqualTo("10012");
    assertThat(OutboxAwait.documents(outbox, 2))
        .extracting(d -> d.orderId())
        .containsExactlyInAnyOrder("10011", "10012");
  }
}
