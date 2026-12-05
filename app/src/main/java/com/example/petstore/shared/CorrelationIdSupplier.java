package com.example.petstore.shared;

/** Supplies the correlation ID for a request (ADR-0015); a fixed test bean replaces it in tests. */
public interface CorrelationIdSupplier {

  String get();
}
