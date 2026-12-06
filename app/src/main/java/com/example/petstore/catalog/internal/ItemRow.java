package com.example.petstore.catalog.internal;

import java.math.BigDecimal;

/** One joined item row (item, item details and product details in one locale). */
record ItemRow(
    String itemId,
    String productId,
    String categoryId,
    String productName,
    String description,
    String image,
    String attr1,
    String attr2,
    String attr3,
    String attr4,
    String attr5,
    BigDecimal listPrice,
    BigDecimal unitCost) {}
