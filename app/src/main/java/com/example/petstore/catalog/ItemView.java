package com.example.petstore.catalog;

import com.example.petstore.shared.Money;
import java.util.List;

/** An item in one locale, with prices in the locale's currency. */
public record ItemView(
    String itemId,
    String productId,
    String categoryId,
    String productName,
    String description,
    String image,
    List<String> attributes,
    Money listPrice,
    Money unitCost) {}
