package com.example.petstore.order;

/**
 * Checkout was asked for with no purchasable line in the cart. Shown as {@code
 * cart_empty_order_error} (HTML) or 409 (REST); see design-spec §10.
 */
public class CartEmptyException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public CartEmptyException() {
    super("The cart has no purchasable line");
  }
}
