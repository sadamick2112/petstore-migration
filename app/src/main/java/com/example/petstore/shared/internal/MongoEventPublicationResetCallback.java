package com.example.petstore.shared.internal;

import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * A test reset ({@code afterClean}) empties the MongoDB event registry, as Flyway {@code clean}
 * dropped the H2 {@code event_publication} table (design-spec §14.1, T-MONGO-NOH2). It deletes the
 * documents rather than dropping the collection, so the registry's indexes stay.
 */
@Component
@Profile("mongo & test")
class MongoEventPublicationResetCallback implements Callback {

  static final String COLLECTION = "event_publication";

  private final MongoTemplate mongo;

  MongoEventPublicationResetCallback(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  @Override
  public boolean supports(Event event, Context context) {
    return event == Event.AFTER_CLEAN;
  }

  @Override
  public boolean canHandleInTransaction(Event event, Context context) {
    return true;
  }

  @Override
  public void handle(Event event, Context context) {
    if (event == Event.AFTER_CLEAN) {
      mongo.remove(new Query(), COLLECTION);
    }
  }

  @Override
  public String getCallbackName() {
    return "mongoEventPublicationReset";
  }
}
