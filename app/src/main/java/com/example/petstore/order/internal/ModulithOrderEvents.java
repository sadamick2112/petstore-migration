package com.example.petstore.order.internal;

import com.example.petstore.order.OrderEvents;
import com.example.petstore.order.OrderPlaced;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes {@link OrderPlaced} on the application event bus, inside the checkout transaction.
 * Spring Modulith stores the publication in the same transaction, so a rollback leaves no
 * publication and no hand-off (FR-64, ADR-0007).
 */
@Component
class ModulithOrderEvents implements OrderEvents {

  private final ApplicationEventPublisher publisher;

  ModulithOrderEvents(ApplicationEventPublisher publisher) {
    this.publisher = publisher;
  }

  @Override
  public void publish(OrderPlaced event) {
    publisher.publishEvent(event);
  }
}
