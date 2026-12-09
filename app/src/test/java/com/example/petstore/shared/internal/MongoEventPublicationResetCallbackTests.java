package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/**
 * A test reset empties the MongoDB event registry, as Flyway {@code clean} dropped the H2 table
 * (design-spec §14.1, T-MONGO-NOH2).
 */
class MongoEventPublicationResetCallbackTests {

  private final MongoTemplate mongo = mock(MongoTemplate.class);
  private final MongoEventPublicationResetCallback callback =
      new MongoEventPublicationResetCallback(mongo);

  @Test
  void handlesAfterCleanOnly() {
    assertThat(callback.supports(Event.AFTER_CLEAN, null)).isTrue();
    assertThat(callback.supports(Event.AFTER_MIGRATE, null)).isFalse();
  }

  @Test
  void afterCleanEmptiesTheEventPublicationCollection() {
    callback.handle(Event.AFTER_CLEAN, null);

    verify(mongo).remove(any(Query.class), eq("event_publication"));
  }

  @Test
  void anotherEventChangesNothing() {
    callback.handle(Event.AFTER_MIGRATE, null);

    verifyNoInteractions(mongo);
  }
}
