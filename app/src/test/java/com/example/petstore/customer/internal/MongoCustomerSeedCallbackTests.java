package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;

/** Flyway clean empties the MongoDB customers, migrate adds the missing demo customers (§14.1). */
class MongoCustomerSeedCallbackTests {

  private final MongoCustomerSeed seed = mock(MongoCustomerSeed.class);
  private final MongoCustomerSeedCallback callback = new MongoCustomerSeedCallback(seed);

  @Test
  void handlesAfterCleanAndAfterMigrateOnly() {
    assertThat(callback.supports(Event.AFTER_CLEAN, null)).isTrue();
    assertThat(callback.supports(Event.AFTER_MIGRATE, null)).isTrue();
    assertThat(callback.supports(Event.BEFORE_CLEAN, null)).isFalse();
    assertThat(callback.supports(Event.BEFORE_MIGRATE, null)).isFalse();
    assertThat(callback.canHandleInTransaction(Event.AFTER_MIGRATE, null)).isTrue();
    assertThat(callback.getCallbackName()).isEqualTo("mongoCustomerSeed");
  }

  @Test
  void cleanClearsTheCustomers() {
    callback.handle(Event.AFTER_CLEAN, mock(Context.class));

    verify(seed).clear();
    verifyNoMoreInteractions(seed);
  }

  @Test
  void migrateAddsTheMissingDemoCustomers() {
    callback.handle(Event.AFTER_MIGRATE, mock(Context.class));

    verify(seed).insertMissing();
    verifyNoMoreInteractions(seed);
  }
}
