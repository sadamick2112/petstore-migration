package com.example.petstore.order;

import com.example.petstore.shared.Money;

/** One purchased line; {@code lineNumber} counts from "0" as in the legacy XML. */
public record OrderLine(
    String categoryId,
    String productId,
    String itemId,
    String lineNumber,
    int quantity,
    Money unitPrice) {}
