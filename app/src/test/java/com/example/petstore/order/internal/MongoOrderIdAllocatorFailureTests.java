package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.petstore.order.OrderIdAllocationException;
import com.mongodb.MongoTimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoDatabaseFactory;

/** A MongoDB failure while allocating is the same typed exception as on H2 (ADR-0006). */
class MongoOrderIdAllocatorFailureTests {

  @Test
  void aMongoFailureIsTheTypedException() {
    MongoDatabaseFactory broken = mock(MongoDatabaseFactory.class);
    when(broken.getMongoDatabase()).thenThrow(new MongoTimeoutException("down"));

    assertThatThrownBy(() -> new MongoOrderIdAllocator(broken).next())
        .isInstanceOf(OrderIdAllocationException.class)
        .hasCauseInstanceOf(MongoTimeoutException.class);
  }

  @Test
  void theCounterIsTheOrderIdDocumentOfCounters() {
    assertThat(MongoOrderIdAllocator.COLLECTION).isEqualTo("counters");
    assertThat(MongoOrderIdAllocator.COUNTER_ID).isEqualTo("orderId");
  }
}
