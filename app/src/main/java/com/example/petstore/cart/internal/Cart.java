package com.example.petstore.cart.internal;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The cart of one HTTP session: item ID to quantity in the order items were first added (FR-53).
 * Only IDs and quantities are stored; prices are read from the catalog at view time. Serializable,
 * so the session can be (NFR-20). Not thread-safe by itself: a session is used by one request at a
 * time per cart operation, and every operation here is synchronized.
 */
public class Cart implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  private final LinkedHashMap<String, Integer> lines = new LinkedHashMap<>();

  public synchronized void add(String itemId) {
    lines.put(itemId, 1);
  }

  public synchronized void remove(String itemId) {
    lines.remove(itemId);
  }

  /** Sets a line that exists; 0 or less removes it; an unknown line is ignored. */
  public synchronized void set(String itemId, int quantity) {
    if (Quantity.isTooLarge(quantity)) {
      throw new IllegalArgumentException("Quantity above " + Quantity.MAX);
    }
    if (!lines.containsKey(itemId)) {
      return;
    }
    if (quantity <= 0) {
      lines.remove(itemId);
    } else {
      lines.put(itemId, quantity);
    }
  }

  public synchronized void clear() {
    lines.clear();
  }

  /** A copy in insertion order. */
  public synchronized Map<String, Integer> quantities() {
    return new LinkedHashMap<>(lines);
  }
}
