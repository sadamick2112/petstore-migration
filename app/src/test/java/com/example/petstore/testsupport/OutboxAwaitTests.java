package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.List;
import org.awaitility.core.ConditionTimeoutException;
import org.junit.jupiter.api.Test;

/** Unit tests for waiting on the outbox (T-CT-BASE criterion 2, design-spec §5). */
class OutboxAwaitTests {

  private static final PlacedOrderDocument DOC = new PlacedOrderDocument("10010", "<x/>");

  /** Empty for the first {@code emptyReads} reads of {@code all()}, then holds one document. */
  static final class DelayedOutbox implements PurchaseOrderOutbox {
    private final int emptyReads;
    private int reads;

    DelayedOutbox(int emptyReads) {
      this.emptyReads = emptyReads;
    }

    @Override
    public void record(String orderId, String xml) {
      throw new UnsupportedOperationException();
    }

    @Override
    public synchronized List<PlacedOrderDocument> all() {
      return reads++ < emptyReads ? List.of() : List.of(DOC);
    }

    @Override
    public void clear() {
      throw new UnsupportedOperationException();
    }
  }

  @Test
  void returnsTheDocumentsOnceTheExpectedNumberArrived() {
    assertThat(OutboxAwait.documents(new DelayedOutbox(3), 1)).containsExactly(DOC);
  }

  @Test
  void returnsAtOnceWhenTheDocumentsAreAlreadyThere() {
    assertThat(OutboxAwait.documents(new DelayedOutbox(0), 1)).containsExactly(DOC);
  }

  @Test
  void timesOutWhenTooFewDocumentsArrive() {
    assertThatThrownBy(() -> OutboxAwait.documents(new DelayedOutbox(0), 2, Duration.ofMillis(200)))
        .isInstanceOf(ConditionTimeoutException.class);
  }

  @Test
  void staysEmptyPassesWhileNothingArrives() {
    OutboxAwait.staysEmpty(new DelayedOutbox(Integer.MAX_VALUE), Duration.ofMillis(200));
  }

  @Test
  void staysEmptyFailsWhenADocumentArrives() {
    assertThatThrownBy(() -> OutboxAwait.staysEmpty(new DelayedOutbox(2), Duration.ofMillis(200)))
        .isInstanceOf(ConditionTimeoutException.class);
  }

  @Test
  void hasATenSecondDefaultTimeout() {
    assertThat(OutboxAwait.DEFAULT_TIMEOUT).isEqualTo(Duration.ofSeconds(10));
  }
}
