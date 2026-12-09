package com.example.petstore.catalog.internal;

import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Reloads the MongoDB catalog after every Flyway migrate (ADR-0024 addendum 2026-12-06). The test
 * reset runs Flyway {@code clean} + {@code migrate} before each test class, so this resets MongoDB
 * per class too, and a dev start loads the seed.
 */
@Component
@Profile("mongo & (dev | test)")
class MongoCatalogSeedCallback implements Callback {

  private final MongoCatalogLoader loader;

  MongoCatalogSeedCallback(MongoCatalogLoader loader) {
    this.loader = loader;
  }

  @Override
  public boolean supports(Event event, Context context) {
    return event == Event.AFTER_MIGRATE;
  }

  @Override
  public boolean canHandleInTransaction(Event event, Context context) {
    return true;
  }

  @Override
  public void handle(Event event, Context context) {
    loader.reload();
  }

  @Override
  public String getCallbackName() {
    return "mongoCatalogSeed";
  }
}
