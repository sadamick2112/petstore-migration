package com.example.petstore.cart;

import com.example.petstore.shared.Money;

/**
 * One cart line as shown in the current locale.
 *
 * @param productId the item's product, for the order line (ADR-0020 addendum 2026-12-06)
 * @param categoryId the product's category, for the order line
 * @param attribute the item's first attribute (legacy {@code item.attribute}), or empty
 * @param name the product name
 * @param unitPrice the list price in the locale's currency; null when the item has no row in the
 *     locale (ADR-0020), in which case the text is the en_US text
 * @param purchasable false for a line without a price in this locale: it is left out of the total
 *     and of the order
 */
public record CartLine(
    String itemId,
    String productId,
    String categoryId,
    String attribute,
    String name,
    int quantity,
    Money unitPrice,
    boolean purchasable) {}
