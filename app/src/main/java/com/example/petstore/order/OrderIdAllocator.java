package com.example.petstore.order;

/** Allocates the next order ID: {@code "1001"} + the next sequence value (ADR-0006). */
public interface OrderIdAllocator {

  String next();
}
