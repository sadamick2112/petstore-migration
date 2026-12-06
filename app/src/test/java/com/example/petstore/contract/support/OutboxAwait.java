package com.example.petstore.contract.support;

import static org.awaitility.Awaitility.await;

import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.List;

/**
 * Waits for the OPC hand-off: {@code OrderPlaced} is delivered after commit, asynchronously, so a
 * test reads the purchase-order XML by waiting for the outbox (design-spec §5, §13).
 */
public final class OutboxAwait {

  /** Generous for an in-process listener; a slow CI machine must not make a test flaky. */
  public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

  private static final Duration POLL_INTERVAL = Duration.ofMillis(25);

  private OutboxAwait() {}

  /** Waits up to {@link #DEFAULT_TIMEOUT} until the outbox holds at least {@code count}. */
  public static List<PlacedOrderDocument> documents(PurchaseOrderOutbox outbox, int count) {
    return documents(outbox, count, DEFAULT_TIMEOUT);
  }

  /**
   * Waits until the outbox holds at least {@code count} documents and returns all of them; assert
   * the exact number in the test.
   */
  public static List<PlacedOrderDocument> documents(
      PurchaseOrderOutbox outbox, int count, Duration timeout) {
    return await("outbox holds " + count + " document(s)")
        .atMost(timeout)
        .pollDelay(Duration.ZERO)
        .pollInterval(POLL_INTERVAL)
        .until(outbox::all, documents -> documents.size() >= count);
  }

  /** Fails if a document appears in the outbox within {@code period} (e.g. after a rollback). */
  public static void staysEmpty(PurchaseOrderOutbox outbox, Duration period) {
    await("outbox stays empty for " + period)
        .during(period)
        .atMost(period.plus(Duration.ofSeconds(1)))
        .pollDelay(Duration.ZERO)
        .pollInterval(POLL_INTERVAL)
        .until(() -> outbox.all().isEmpty());
  }
}
