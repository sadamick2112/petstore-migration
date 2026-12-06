package com.example.petstore.order.internal;

/** The order ID format of ADR-0006 and FR-60: {@code "1001"} + the counter, unpadded. */
final class OrderIds {

  private static final String PREFIX = "1001";

  private OrderIds() {}

  static String format(long sequenceValue) {
    return PREFIX + sequenceValue;
  }
}
