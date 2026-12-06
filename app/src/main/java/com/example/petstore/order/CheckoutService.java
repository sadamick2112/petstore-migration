package com.example.petstore.order;

import com.example.petstore.customer.ContactInfo;

/** Checkout of the session cart (design-spec §3, FR-59 to FR-68). */
public interface CheckoutService {

  /**
   * Places an order for the cart of the current session, in one transaction. The contacts must
   * already be valid (the web layers validate them); nothing else is checked.
   *
   * <p>Order of work: the empty-cart check, then the order ID, then {@link OrderPlaced} is
   * published; the cart is emptied only after the transaction commits. Any failure rolls back, so
   * nothing is handed off and the cart is kept (FR-66).
   *
   * @param userId the signed-on user
   * @param billTo the billing contact (also the order's e-mail address)
   * @param shipTo the shipping contact
   * @throws CartEmptyException if no purchasable line is in the cart; no order ID is used (FR-61)
   * @throws OrderIdAllocationException if the order ID cannot be allocated
   */
  PlacedOrder checkout(String userId, ContactInfo billTo, ContactInfo shipTo);
}
