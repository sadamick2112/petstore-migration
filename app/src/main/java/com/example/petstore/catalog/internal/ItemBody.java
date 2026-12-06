package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.ItemView;
import java.util.List;

/** The {@code Item} schema of design-spec §4. */
record ItemBody(
    String itemId,
    String productId,
    String categoryId,
    String productName,
    String description,
    List<String> attributes,
    String image,
    MoneyBody listPrice,
    MoneyBody unitCost) {

  static ItemBody of(ItemView item) {
    return new ItemBody(
        item.itemId(),
        item.productId(),
        item.categoryId(),
        item.productName(),
        item.description(),
        item.attributes(),
        item.image(),
        MoneyBody.of(item.listPrice()),
        MoneyBody.of(item.unitCost()));
  }
}
