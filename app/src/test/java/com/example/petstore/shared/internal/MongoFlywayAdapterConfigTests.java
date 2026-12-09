package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * The test-only Flyway on {@code test & mongo}: the locked reset's {@code clean()} and {@code
 * migrate()} fire the MongoDB callbacks, with no database behind them (T-MONGO-NOH2).
 */
class MongoFlywayAdapterConfigTests {

  private final Callback callback = mock(Callback.class);
  private final Flyway flyway = new MongoFlywayAdapterConfig().flyway(List.of(callback));

  @Test
  void hasNoDatabase() {
    assertThat(flyway.getConfiguration().getDataSource()).isNull();
  }

  @Test
  void cleanThenMigrateFireAfterCleanThenAfterMigrate() {
    when(callback.supports(any(), any())).thenReturn(true);

    flyway.clean();
    flyway.migrate();

    InOrder order = inOrder(callback);
    order.verify(callback).handle(Event.AFTER_CLEAN, null);
    order.verify(callback).handle(Event.AFTER_MIGRATE, null);
  }

  @Test
  void anUnsupportedEventIsNotFired() {
    when(callback.supports(any(), any())).thenReturn(false);

    flyway.clean();
    flyway.migrate();

    verify(callback, never()).handle(any(), any());
  }
}
