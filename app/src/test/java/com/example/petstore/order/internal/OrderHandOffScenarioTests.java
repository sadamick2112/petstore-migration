package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.example.petstore.order.OrderCard;
import com.example.petstore.order.OrderContact;
import com.example.petstore.order.OrderLine;
import com.example.petstore.order.OrderPlaced;
import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import com.example.petstore.shared.Money;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.test.EnableScenarios;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * The OPC hand-off through the event publication registry (design-spec §5, FR-64, NFR-18): the
 * listener runs after the publishing transaction, writes the document, and a listener failure
 * leaves the publication incomplete until it is resubmitted.
 */
@SpringBootTest
@ActiveProfiles("test")
@EnableScenarios
@MockitoSpyBean(types = PurchaseOrderOutbox.class)
class OrderHandOffScenarioTests {

  private final PurchaseOrderOutbox outbox;
  private final EventPublicationRepository publications;
  private final IncompleteEventPublications incomplete;

  OrderHandOffScenarioTests(
      PurchaseOrderOutbox outbox,
      EventPublicationRepository publications,
      IncompleteEventPublications incomplete) {
    this.outbox = outbox;
    this.publications = publications;
    this.incomplete = incomplete;
  }

  private static OrderPlaced event(String orderId) {
    OrderContact contact =
        new OrderContact("F", "G", "1 St", "", "City", "Texas", "75001", "USA", "a@b.c", "555");
    return new OrderPlaced(
        orderId,
        "j2ee",
        "a@b.c",
        LocalDate.of(2026, 1, 15),
        Locale.of("en", "US"),
        contact,
        contact,
        new OrderCard("****2334", "Duke Express", "10/2001"),
        List.of(new OrderLine("FISH", "FI-SW-01", "EST-1", "0", 2, Money.of("16.50", "USD"))),
        Money.of("33.00", "USD"));
  }

  @BeforeEach
  void clean() {
    outbox.clear();
  }

  /** Leaves nothing incomplete for the next class's reset (design-spec §13). */
  @AfterEach
  void settle() {
    reset(outbox);
    incomplete.resubmitIncompletePublications(p -> true);
    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> publications.findIncompletePublications().isEmpty());
  }

  @Test
  void aPublishedOrderIsHandedOffAsPurchaseOrderXml(Scenario scenario) {
    scenario
        .publish(event("90001"))
        .andWaitForStateChange(outbox::all)
        .andVerify(documents ->
            assertThat(documents)
                .extracting(PlacedOrderDocument::orderId)
                .containsExactly("90001"));

    assertThat(outbox.all().get(0).xml())
        .contains("<OrderId>90001</OrderId>", "<TotalPrice>33.00</TotalPrice>");
    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> publications.findIncompletePublications().isEmpty());
  }

  @Test
  void aListenerFailureLeavesThePublicationIncompleteAndItCanBeResubmitted(Scenario scenario)
      throws Exception {
    doThrow(new IllegalStateException("OPC is down")).when(outbox).record(any(), any());

    scenario.publish(event("90002")).andWaitForStateChange(() -> failedOnce());

    assertThat(outbox.all()).isEmpty();
    assertThat(publications.findIncompletePublications()).hasSize(1);

    reset(outbox);
    incomplete.resubmitIncompletePublications(p -> true);

    await().atMost(Duration.ofSeconds(10)).until(() -> !outbox.all().isEmpty());
    assertThat(outbox.all()).extracting(PlacedOrderDocument::orderId).containsExactly("90002");
    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> publications.findIncompletePublications().isEmpty());
  }

  /** Non-null once the failing listener has run and its publication is still incomplete. */
  private Boolean failedOnce() {
    try {
      verify(outbox, timeout(100)).record(any(), any());
    } catch (AssertionError notYet) {
      return null;
    }
    return publications.findIncompletePublications().isEmpty() ? null : Boolean.TRUE;
  }
}
