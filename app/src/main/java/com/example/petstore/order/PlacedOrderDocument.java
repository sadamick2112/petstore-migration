package com.example.petstore.order;

/** A PurchaseOrder 1.1 XML document handed to OPC. {@code toString} omits the XML in T-ORDER. */
public record PlacedOrderDocument(String orderId, String xml) {}
