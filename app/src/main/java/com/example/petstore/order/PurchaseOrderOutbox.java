package com.example.petstore.order;

import java.util.List;

/**
 * Port for the OPC hand-off (ADR-0007). {@code InMemoryPurchaseOrderOutbox} is the only
 * implementation.
 */
public interface PurchaseOrderOutbox {

  void record(String orderId, String xml);

  List<PlacedOrderDocument> all();

  void clear();
}
