package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.FixedTestBeans;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.order.OrderEvents;
import com.example.petstore.order.OrderIdAllocator;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-66: if a step inside the checkout transaction fails, the user sees {@code
 * general_error.screen}, nothing is handed off and the cart is kept.
 *
 * <p>Legacy: {@code OrderEJBAction.java:99-110,147-168} and {@code
 * ShoppingCartLocalEJB.java:146-148} (cart emptied and failures swallowed, AUD-29, AUD-31, AUD-35).
 * Deviation (ADR-0007; the addendum names this ADR for keeping the cart). Failure seams
 * (design-spec §13): {@code OrderIdAllocator.next} throws {@code
 * DataAccessResourceFailureException}; {@code OrderEvents.publish} calls the real method, then
 * throws. Texts: {@code contract/text/en_US.tsv} ({@code general_error.jsp:62}).
 */
@Tag("order")
@Tag("deviation")
@MockitoSpyBean(types = {OrderIdAllocator.class, OrderEvents.class})
class CheckoutFailureContractTest extends OrderContract {

  private final OrderIdAllocator ids;
  private final OrderEvents events;

  CheckoutFailureContractTest(
      MockMvc mvc, PurchaseOrderOutbox outbox, OrderIdAllocator ids, OrderEvents events) {
    super(mvc, outbox);
    this.ids = ids;
    this.events = events;
  }

  private void assertFailedCheckout(MockHttpSession session) throws Exception {
    int before = handedOff();
    String html =
        Pages.body(
            placeOrder(session, checkoutForm())
                .andExpect(status().isInternalServerError())
                .andReturn());

    assertThat(Pages.text(html))
        .contains(LegacyText.get("en_US", "general_error.heading"))
        .contains(FixedTestBeans.CORRELATION_ID);
    OutboxAwait.staysAt(outbox, before, Duration.ofSeconds(2));
    String cart = page(get("/cart.screen").session(session), status().isOk());
    assertThat(Pages.links(cart, "item.screen"))
        .extracting(l -> l.params().get("item_id"))
        .contains("EST-1");
  }

  @Test
  @DisplayName(
      "[FR-66][ADR-0007] an order ID allocation failure shows the error and keeps the cart")
  void idAllocationFailure() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);
    doThrow(new DataAccessResourceFailureException("sequence down")).when(ids).next();

    assertFailedCheckout(session);
  }

  @Test
  @DisplayName("[FR-66][ADR-0007] an event publication failure shows the error and keeps the cart")
  void publicationFailure() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);
    doAnswer(
            invocation -> {
              invocation.callRealMethod();
              throw new IllegalStateException("publication failed");
            })
        .when(events)
        .publish(any());

    assertFailedCheckout(session);
  }
}
