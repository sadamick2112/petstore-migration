package com.example.petstore.order;

/** Publishes {@link OrderPlaced} in the checkout transaction (design-spec §5). */
public interface OrderEvents {

  void publish(OrderPlaced event);
}
