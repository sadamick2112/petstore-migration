package com.example.petstore.cart.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The {@code itemQuantity_<itemId>} fields of an update request, split into the quantities to apply
 * and the items whose quantity is above the cap (those lines stay as they are).
 */
record QuantityUpdate(Map<String, Integer> accepted, List<String> tooLarge) {

  private static final String PREFIX = "itemQuantity_";

  static QuantityUpdate from(Map<String, String> params) {
    Map<String, Integer> accepted = new LinkedHashMap<>();
    List<String> tooLarge = new ArrayList<>();
    params.forEach((name, value) -> {
      if (name.startsWith(PREFIX)) {
        String itemId = name.substring(PREFIX.length());
        int quantity = Quantity.parse(value);
        if (Quantity.isTooLarge(quantity)) {
          tooLarge.add(itemId);
        } else {
          accepted.put(itemId, quantity);
        }
      }
    });
    return new QuantityUpdate(accepted, tooLarge);
  }
}
