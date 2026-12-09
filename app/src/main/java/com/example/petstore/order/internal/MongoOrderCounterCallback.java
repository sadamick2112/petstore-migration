package com.example.petstore.order.internal;

import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * A Flyway clean drops {@code order_id_seq}, so it also drops the MongoDB counter, which then
 * starts again at 1 (design-spec §14.1). Clean runs only in tests, before each test class.
 */
@Component
@Profile("mongo & (dev | test)")
class MongoOrderCounterCallback implements Callback {

  private final MongoTemplate mongo;

  MongoOrderCounterCallback(MongoTemplate mongo) {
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
    mongo.dropCollection(MongoOrderIdAllocator.COLLECTION);
  }

  @Override
  public String getCallbackName() {
    return "mongoOrderCounter";
  }
}
