package com.example.petstore.cart;

import com.example.petstore.shared.NotFoundException;

/**
 * The session cart (design-spec §1, ADR-0020). Every call works on the cart of the current HTTP
 * session and reads item data from {@code catalog} in the session locale.
 */
public interface CartService {

  /**
   * Returns the cart priced in the current locale. A line with no row in the locale keeps its en_US
   * text and has no price. A failing catalog lookup is not hidden (FR-74).
   */
  CartView view();

  /**
   * Adds the item with quantity 1; an item already in the cart goes back to 1 and keeps its
   * position (FR-49).
   *
   * @throws NotFoundException if the item is unknown or has no row in the current locale (FR-55);
   *     the cart is unchanged
   */
  void add(String itemId);

  /** Removes the line; an item that is not in the cart is ignored (FR-50). */
  void remove(String itemId);

  /**
   * Sets the quantity of a line already in the cart; 0 or less removes it. An item that is not in
   * the cart is ignored.
   *
   * @throws IllegalArgumentException if the quantity is above 999 (FR-54); the line is unchanged
   */
  void setQuantity(String itemId, int quantity);

  /** Empties the cart. {@code order} calls this after the checkout transaction commits. */
  void clear();
}
