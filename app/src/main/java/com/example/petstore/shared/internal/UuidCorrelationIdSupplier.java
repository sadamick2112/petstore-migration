package com.example.petstore.shared.internal;

import com.example.petstore.shared.CorrelationIdSupplier;
import java.util.UUID;

/**
 * Random UUIDs, the production source (ADR-0015: the one documented exception to "IDs come from a
 * sequence", because a correlation ID is never stored as data).
 */
class UuidCorrelationIdSupplier implements CorrelationIdSupplier {

  @Override
  public String get() {
    return UUID.randomUUID().toString();
  }
}
