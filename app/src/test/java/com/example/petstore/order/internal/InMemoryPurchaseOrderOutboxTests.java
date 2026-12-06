package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.order.PlacedOrderDocument;
import org.junit.jupiter.api.Test;

class InMemoryPurchaseOrderOutboxTests {

  private final InMemoryPurchaseOrderOutbox outbox = new InMemoryPurchaseOrderOutbox();

  @Test
  void recordsInOrderAndClears() {
    outbox.record("10011", "<a/>");
    outbox.record("10012", "<b/>");

    assertThat(outbox.all())
        .containsExactly(
            new PlacedOrderDocument("10011", "<a/>"), new PlacedOrderDocument("10012", "<b/>"));

    outbox.clear();
    assertThat(outbox.all()).isEmpty();
  }

  @Test
  void allReturnsASnapshot() {
    outbox.record("10011", "<a/>");
    var snapshot = outbox.all();

    outbox.record("10012", "<b/>");

    assertThat(snapshot).hasSize(1);
  }
}
