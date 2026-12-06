package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.example.petstore.cart.CartService;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.order.CheckoutService;
import com.example.petstore.order.PlacedOrder;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * NFR-13: a checkout and its hand-off log neither the order XML, nor a card number, nor an address
 * or name from the order. The values are unique markers, and every log line of the run (message,
 * arguments and stack trace) is searched.
 */
@SpringBootTest
@ActiveProfiles("test")
class OrderLoggingTests {

  private final CartService cart;
  private final CheckoutService checkout;
  private final PurchaseOrderOutbox outbox;

  private ListAppender<ILoggingEvent> appender;
  private Logger root;

  OrderLoggingTests(CartService cart, CheckoutService checkout, PurchaseOrderOutbox outbox) {
    this.cart = cart;
    this.checkout = checkout;
    this.outbox = outbox;
  }

  @BeforeEach
  void capture() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(new MockHttpSession());
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    outbox.clear();
    // Default levels for libraries (INFO, as in dev and prod); the application's own code at DEBUG.
    ((Logger) LoggerFactory.getLogger("com.example.petstore")).setLevel(Level.DEBUG);
    root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    appender = new ListAppender<>();
    appender.start();
    root.addAppender(appender);
  }

  @AfterEach
  void release() {
    ((Logger) LoggerFactory.getLogger("com.example.petstore")).setLevel(null);
    root.detachAppender(appender);
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void checkoutAndHandOffLogNoOrderData() {
    ContactInfo contact =
        new ContactInfo(
            "Zqfamily",
            "Zqgiven",
            "9 Zqstreet Way",
            "Zqunit 7",
            "Zqcity",
            "Texas",
            "99887",
            "USA",
            "555-0199",
            "zq@example.com");
    cart.add("EST-1");

    PlacedOrder placed = checkout.checkout("j2ee", contact, contact);

    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> outbox.all().stream().anyMatch(d -> d.orderId().equals(placed.orderId())));
    String xml = outbox.all().get(0).xml();
    assertThat(xml).contains("Zqfamily"); // the marker really is in the order data
    String logs = everythingLogged();

    assertThat(logs)
        .doesNotContain("Zqfamily", "Zqgiven", "Zqstreet", "Zqunit", "Zqcity", "99887", "555-0199")
        .doesNotContain("zq@example.com", "<PurchaseOrder", "DOCTYPE", "2334", "Duke Express");
    assertThat(logs).contains(placed.orderId());
  }

  private String everythingLogged() {
    StringBuilder all = new StringBuilder();
    List<ILoggingEvent> events = List.copyOf(appender.list);
    for (ILoggingEvent event : events) {
      all.append(event.getFormattedMessage()).append('\n');
      if (event.getThrowableProxy() != null) {
        all.append(ThrowableProxyUtil.asString(event.getThrowableProxy())).append('\n');
      }
    }
    return all.toString();
  }
}
