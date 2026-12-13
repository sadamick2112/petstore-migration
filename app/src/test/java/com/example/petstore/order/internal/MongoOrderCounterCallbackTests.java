package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

/** Flyway clean restarts the MongoDB order-ID counter, as it drops {@code order_id_seq} (§14.1). */
class MongoOrderCounterCallbackTests {

  private final MongoTemplate mongo = mock(MongoTemplate.class);
  private final MongoOrderCounterCallback callback = new MongoOrderCounterCallback(mongo);

  @Test
  void handlesAfterCleanOnly() {
    assertThat(callback.supports(Event.AFTER_CLEAN, null)).isTrue();
    assertThat(callback.supports(Event.AFTER_MIGRATE, null)).isFalse();
    assertThat(callback.canHandleInTransaction(Event.AFTER_CLEAN, null)).isTrue();
    assertThat(callback.getCallbackName()).isEqualTo("mongoOrderCounter");
  }

  @Test
  void cleanDropsTheCounters() {
    callback.handle(Event.AFTER_CLEAN, mock(Context.class));

    verify(mongo).dropCollection(MongoOrderIdAllocator.COLLECTION);
  }
}
