package com.example.petstore.cart;

import com.example.petstore.shared.Money;
import java.util.List;

/**
 * The cart for display, in insertion order.
 *
 * @param count the number of distinct lines (AUD-42: legacy {@code getCount()}), not the quantity
 * @param total the sum over the purchasable lines, in the locale's currency (zero when there are
 *     none)
 */
public record CartView(List<CartLine> lines, int count, Money total) {}
