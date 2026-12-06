package com.example.petstore.order.internal;

import com.example.petstore.order.OrderPlaced;
import com.example.petstore.order.PurchaseOrderOutbox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * The OPC adapter (design-spec §5, ADR-0007): after the checkout commits, on another thread and in
 * its own transaction, turns the event into PurchaseOrder 1.1 XML and records it in the outbox. If
 * it fails, the user already has the confirmation and the publication stays incomplete until it is
 * resubmitted (NFR-18). It logs the order ID only, never the XML or card (NFR-13).
 */
@Component
class OpcHandoffListener {

  private static final Logger log = LoggerFactory.getLogger(OpcHandoffListener.class);

  private final PurchaseOrderOutbox outbox;

  OpcHandoffListener(PurchaseOrderOutbox outbox) {
    this.outbox = outbox;
  }

  @ApplicationModuleListener
  void on(OrderPlaced event) {
    outbox.record(event.orderId(), PurchaseOrderXml.write(event));
    log.info("Order {} handed off", event.orderId());
  }
}
