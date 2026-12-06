package com.example.petstore.order;

/** A PurchaseOrder 1.1 XML document handed to OPC. {@code toString} omits the XML (NFR-13). */
public record PlacedOrderDocument(String orderId, String xml) {

  @Override
  public String toString() {
    return "PlacedOrderDocument[orderId=" + orderId + "]";
  }
}
