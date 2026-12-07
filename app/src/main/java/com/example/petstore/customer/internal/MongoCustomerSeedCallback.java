package com.example.petstore.customer.internal;

import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Keeps the MongoDB customers in step with Flyway (design-spec §14.1): a clean empties them and a
 * migrate adds the missing demo customers. The locked {@code FlywayResetExtension} therefore resets
 * them before each test class.
 */
@Component
@Profile("mongo & (dev | test)")
class MongoCustomerSeedCallback implements Callback {

  private final MongoCustomerSeed seed;

  MongoCustomerSeedCallback(MongoCustomerSeed seed) {
    this.seed = seed;
  }

  @Override
  public boolean supports(Event event, Context context) {
    return event == Event.AFTER_CLEAN || event == Event.AFTER_MIGRATE;
  }

  @Override
  public boolean canHandleInTransaction(Event event, Context context) {
    return true;
  }

  @Override
  public void handle(Event event, Context context) {
    if (event == Event.AFTER_CLEAN) {
      seed.clear();
    } else {
      seed.insertMissing();
    }
  }

  @Override
  public String getCallbackName() {
    return "mongoCustomerSeed";
  }
}
