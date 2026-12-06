package com.example.petstore.cart.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QuantityUpdateTests {

  @Test
  void readsOnlyItemQuantityParameters() {
    Map<String, String> params = new LinkedHashMap<>();
    params.put("action", "update");
    params.put("_csrf", "t");
    params.put("itemQuantity_EST-1", "3");
    params.put("itemQuantity_EST-4", "abc");
    params.put("itemQuantity_EST-5", "1000");

    QuantityUpdate update = QuantityUpdate.from(params);

    assertThat(update.accepted()).containsExactly(Map.entry("EST-1", 3), Map.entry("EST-4", 0));
    assertThat(update.tooLarge()).containsExactly("EST-5");
  }
}
