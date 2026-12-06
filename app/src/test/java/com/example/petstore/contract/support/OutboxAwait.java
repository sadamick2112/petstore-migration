package com.example.petstore.contract.support;

import static org.awaitility.Awaitility.await;

import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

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

  /** Waits up to {@link #DEFAULT_TIMEOUT} for the document of one order. */
  public static PlacedOrderDocument document(PurchaseOrderOutbox outbox, String orderId) {
    return document(outbox, orderId, DEFAULT_TIMEOUT);
  }

  /**
   * Waits for the document of one order and returns it. Methods of a class share the outbox and run
   * in random order, so a test reads its own order by ID, not by position.
   */
  public static PlacedOrderDocument document(
      PurchaseOrderOutbox outbox, String orderId, Duration timeout) {
    return await("outbox holds order " + orderId)
        .atMost(timeout)
        .pollDelay(Duration.ZERO)
        .pollInterval(POLL_INTERVAL)
        .until(
            () -> outbox.all().stream().filter(d -> d.orderId().equals(orderId)).findFirst(),
            Optional::isPresent)
        .orElseThrow();
  }

  /**
   * Fails if the outbox grows beyond {@code count} documents within {@code period}: "nothing was
   * handed off" measured against the count before the action.
   */
  public static void staysAt(PurchaseOrderOutbox outbox, int count, Duration period) {
    await("outbox stays at " + count + " document(s) for " + period)
        .during(period)
        .atMost(period.plus(Duration.ofSeconds(1)))
        .pollDelay(Duration.ZERO)
        .pollInterval(POLL_INTERVAL)
        .until(() -> outbox.all().size() == count);
  }
}
