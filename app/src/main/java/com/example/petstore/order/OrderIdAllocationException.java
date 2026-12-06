package com.example.petstore.order;

/**
 * The order ID could not be allocated (ADR-0006); a 500 {@code general_error} (design-spec §10).
 */
public class OrderIdAllocationException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public OrderIdAllocationException(Throwable cause) {
    super("Could not allocate an order ID", cause);
  }
}
