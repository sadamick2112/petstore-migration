package com.example.petstore.contract.order;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.order.OrderEvents;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-64: the order is handed off only if checkout commits; a checkout that rolls back hands off
 * nothing.
 *
 * <p>Legacy: {@code AsyncSenderEJB.java:68-90} sent the JMS message inside the container
 * transaction ({@code LS/components/asyncsender/src/ejb-jar.xml:122-132}), so a rollback sent
 * nothing (AUD-30). Failure seam (design-spec §13): {@code OrderEvents.publish} calls the real
 * method, then throws {@code IllegalStateException} (rollback after publication).
 */
@Tag("order")
@Tag("parity")
@MockitoSpyBean(types = OrderEvents.class)
class RollbackHandOffContractTest extends OrderContract {

  private final OrderEvents events;

  RollbackHandOffContractTest(MockMvc mvc, PurchaseOrderOutbox outbox, OrderEvents events) {
    super(mvc, outbox);
    this.events = events;
  }

  @Test
  @DisplayName("[FR-64] a checkout that rolls back after publishing hands off nothing")
  void rollbackHandsOffNothing() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);
    doAnswer(
            invocation -> {
              invocation.callRealMethod();
              throw new IllegalStateException("rollback after publication");
            })
        .when(events)
        .publish(any());

    placeOrder(session, checkoutForm()).andExpect(status().isInternalServerError());

    OutboxAwait.staysEmpty(outbox, Duration.ofSeconds(2));
  }
}
