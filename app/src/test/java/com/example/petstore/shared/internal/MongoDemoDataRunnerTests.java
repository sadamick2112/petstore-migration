package com.example.petstore.shared.internal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

/**
 * Without Flyway on {@code mongo & dev}, the runner fires the seed callbacks Flyway's {@code
 * afterMigrate} used to fire, and nothing else (design-spec §14.1, T-MONGO-NOH2).
 */
class MongoDemoDataRunnerTests {

  private static Callback supporting(Event event) {
    Callback callback = mock(Callback.class);
    when(callback.supports(any(), any())).thenAnswer(call -> call.getArgument(0) == event);
    return callback;
  }

  @Test
  void firesAfterMigrateOnTheCallbacksThatSupportIt() throws Exception {
    Callback seed = supporting(Event.AFTER_MIGRATE);
    Callback cleanOnly = supporting(Event.AFTER_CLEAN);

    new MongoDemoDataRunner(List.of(seed, cleanOnly)).run(new DefaultApplicationArguments());

    verify(seed).handle(Event.AFTER_MIGRATE, null);
    verify(cleanOnly, never()).handle(any(), any());
  }

  @Test
  void neverFiresAfterClean() throws Exception {
    Callback both = mock(Callback.class);
    when(both.supports(any(), any())).thenReturn(true);

    new MongoDemoDataRunner(List.of(both)).run(new DefaultApplicationArguments());

    verify(both).handle(Event.AFTER_MIGRATE, null);
    verify(both, never()).handle(Event.AFTER_CLEAN, null);
  }
}
