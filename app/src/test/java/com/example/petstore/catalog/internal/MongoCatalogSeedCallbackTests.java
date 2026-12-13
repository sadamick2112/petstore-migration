package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;

/** The Flyway hook that resets MongoDB with every migrate (ADR-0024 addendum 2026-12-06). */
class MongoCatalogSeedCallbackTests {

  private final MongoCatalogLoader loader = mock(MongoCatalogLoader.class);
  private final MongoCatalogSeedCallback callback = new MongoCatalogSeedCallback(loader);

  @Test
  void handlesOnlyAfterMigrate() {
    assertThat(callback.supports(Event.AFTER_MIGRATE, null)).isTrue();
    assertThat(callback.supports(Event.AFTER_CLEAN, null)).isFalse();
    assertThat(callback.supports(Event.BEFORE_MIGRATE, null)).isFalse();
    assertThat(callback.canHandleInTransaction(Event.AFTER_MIGRATE, null)).isTrue();
    assertThat(callback.getCallbackName()).isEqualTo("mongoCatalogSeed");
  }

  @Test
  void reloadsTheCatalog() {
    callback.handle(Event.AFTER_MIGRATE, mock(Context.class));

    verify(loader).reload();
  }
}
