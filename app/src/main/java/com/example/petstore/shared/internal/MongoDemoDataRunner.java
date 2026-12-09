package com.example.petstore.shared.internal;

import java.util.List;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Event;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * On {@code mongo & dev} no Flyway runs, so this fires the modules' {@code afterMigrate} callbacks
 * instead: the catalog is reloaded and missing demo accounts are added, as before (design-spec
 * §14.1, T-MONGO-NOH2). It runs once all singletons exist and before the web server starts, as
 * Flyway did, so no request sees a half-loaded catalog. The callbacks ignore the Flyway context, so
 * it is null. {@code prod,mongo} has no seeding (ADR-0024).
 */
@Component
@Profile("mongo & dev")
class MongoDemoDataRunner implements SmartInitializingSingleton {

  private final List<Callback> callbacks;

  MongoDemoDataRunner(List<Callback> callbacks) {
    this.callbacks = callbacks;
  }

  @Override
  public void afterSingletonsInstantiated() {
    for (Callback callback : callbacks) {
      if (callback.supports(Event.AFTER_MIGRATE, null)) {
        callback.handle(Event.AFTER_MIGRATE, null);
      }
    }
  }
}
