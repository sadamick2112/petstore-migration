package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Random UUIDs in production (ADR-0015 exception to "IDs come from a sequence"). */
class UuidCorrelationIdSupplierTests {

  private final UuidCorrelationIdSupplier supplier = new UuidCorrelationIdSupplier();

  @Test
  void returnsAUuidEachTime() {
    String first = supplier.get();
    String second = supplier.get();

    assertThat(UUID.fromString(first)).isNotNull();
    assertThat(second).isNotEqualTo(first);
  }
}
