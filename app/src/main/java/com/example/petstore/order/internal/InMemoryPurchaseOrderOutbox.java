package com.example.petstore.order.internal;

import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;

/**
 * The stub for OPC (design-spec §5, ADR-0007): keeps the handed-off documents in memory. It is
 * written by the listener's thread and read by tests and requests, so it is thread-safe. Documents
 * are lost on restart; the event publication registry resubmits incomplete hand-offs.
 */
@Component
class InMemoryPurchaseOrderOutbox implements PurchaseOrderOutbox {

  private final List<PlacedOrderDocument> documents = new CopyOnWriteArrayList<>();

  @Override
  public void record(String orderId, String xml) {
    documents.add(new PlacedOrderDocument(orderId, xml));
  }

  @Override
  public List<PlacedOrderDocument> all() {
    return List.copyOf(documents);
  }

  @Override
  public void clear() {
    documents.clear();
  }
}
