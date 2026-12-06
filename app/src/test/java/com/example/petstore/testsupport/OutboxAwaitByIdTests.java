package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.awaitility.core.ConditionTimeoutException;
import org.junit.jupiter.api.Test;

/**
 * Waiting for one order's document and checking that nothing more is handed off (contract review
 * finding B3: methods of a class share the outbox and run in random order).
 */
class OutboxAwaitByIdTests {

  /** Holds {@code initial}, and gains {@code late} from the {@code arriveOnRead}-th read on. */
  static final class Outbox implements PurchaseOrderOutbox {
    private final List<PlacedOrderDocument> initial;
    private final PlacedOrderDocument late;
    private final int arriveOnRead;
    private int reads;

    Outbox(List<PlacedOrderDocument> initial, PlacedOrderDocument late, int arriveOnRead) {
      this.initial = initial;
      this.late = late;
      this.arriveOnRead = arriveOnRead;
    }

    @Override
    public void record(String orderId, String xml) {
      throw new UnsupportedOperationException();
    }

    @Override
    public synchronized List<PlacedOrderDocument> all() {
      List<PlacedOrderDocument> docs = new ArrayList<>(initial);
      if (late != null && ++reads >= arriveOnRead) {
        docs.add(late);
      }
      return docs;
    }

    @Override
    public void clear() {
      throw new UnsupportedOperationException();
    }
  }

  private static final PlacedOrderDocument OTHER = new PlacedOrderDocument("10011", "<a/>");
  private static final PlacedOrderDocument MINE = new PlacedOrderDocument("10012", "<b/>");

  @Test
  void returnsTheDocumentOfThatOrderOnceItArrives() {
    Outbox outbox = new Outbox(List.of(OTHER), MINE, 3);

    assertThat(OutboxAwait.document(outbox, "10012")).isEqualTo(MINE);
  }

  @Test
  void timesOutWhenThatOrderNeverArrives() {
    Outbox outbox = new Outbox(List.of(OTHER), null, 0);

    assertThatThrownBy(() -> OutboxAwait.document(outbox, "10012", Duration.ofMillis(200)))
        .isInstanceOf(ConditionTimeoutException.class);
  }

  @Test
  void staysAtPassesWhileTheCountDoesNotGrow() {
    OutboxAwait.staysAt(new Outbox(List.of(OTHER), null, 0), 1, Duration.ofMillis(200));
  }

  @Test
  void staysAtFailsWhenADocumentArrives() {
    Outbox outbox = new Outbox(List.of(OTHER), MINE, 2);

    assertThatThrownBy(() -> OutboxAwait.staysAt(outbox, 1, Duration.ofMillis(200)))
        .isInstanceOf(ConditionTimeoutException.class);
  }
}
